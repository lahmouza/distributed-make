package fr.ensimag.sysd.dist;

import fr.ensimag.sysd.dist.Protocol.ExecuteTask;
import fr.ensimag.sysd.dist.Protocol.FileChunk;
import fr.ensimag.sysd.dist.Protocol.MasterCommand;
import fr.ensimag.sysd.dist.Protocol.RegisterWorker;
import fr.ensimag.sysd.dist.Protocol.Registered;
import fr.ensimag.sysd.dist.Protocol.Shutdown;
import fr.ensimag.sysd.dist.Protocol.TaskDone;
import fr.ensimag.sysd.dist.Protocol.TaskFailed;
import fr.ensimag.sysd.dist.Protocol.WorkerCommand;
import fr.ensimag.sysd.launcher.ProcessLauncher;
import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.ActorRefResolver;
import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.DispatcherSelector;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;
import org.apache.pekko.actor.typed.javadsl.TimerScheduler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Worker : un par machine, avec autant de slots que de cœurs. Il exécute les tâches
 * envoyées par le maître dans un répertoire local (/tmp), jamais sur NFS.
 */
public final class MakeWorker extends AbstractBehavior<WorkerCommand> {

    public record Settings(String masterHostPort, String host, int slots, Path workDir, Path toolsDir,
                           int chunkSize) {
    }

    /** Message interne : fin d'une recette exécutée sur le dispatcher bloquant. */
    private record CommandFinished(ExecuteTask task, ProcessLauncher.Result result, Throwable error)
            implements WorkerCommand {
    }

    private record RetryRegister() implements WorkerCommand {
    }

    private record MasterLost() implements WorkerCommand {
    }

    public static Behavior<WorkerCommand> create(Settings s) {
        return Behaviors.setup(ctx -> Behaviors.withTimers(timers -> new MakeWorker(ctx, timers, s)));
    }

    private final Settings s;
    private final TimerScheduler<WorkerCommand> timers;
    private final ActorRef<MasterCommand> masterGuess;
    private final FileTransfer.Receiver receiver;
    private final ProcessLauncher launcher;
    private final Executor blocking;
    private final Path logDir;
    private boolean registered;

    private MakeWorker(ActorContext<WorkerCommand> ctx, TimerScheduler<WorkerCommand> timers, Settings s)
            throws IOException {
        super(ctx);
        this.s = s;
        this.timers = timers;
        Files.createDirectories(s.workDir());
        this.logDir = Files.createDirectories(s.workDir().resolve(".sysd-logs"));
        linkTools(s.toolsDir(), s.workDir());
        this.receiver = new FileTransfer.Receiver(s.workDir());
        this.launcher = new ProcessLauncher(s.workDir(), s.toolsDir());
        this.blocking = ctx.getSystem().dispatchers()
                .lookup(DispatcherSelector.fromConfig("sysd.blocking-dispatcher"));
        String path = fr.ensimag.sysd.common.PekkoConfig.guardianPath(s.masterHostPort());
        this.masterGuess = ActorRefResolver.get(ctx.getSystem()).resolveActorRef(path);
        ctx.getLog().info("worker {} ({} slots, répertoire {}) -> maître {}", s.host(), s.slots(),
                s.workDir(), path);
        register();
        // le maître n'est peut-être pas encore démarré : on réessaie jusqu'à l'accusé Registered
        timers.startTimerWithFixedDelay("register", new RetryRegister(), Duration.ofSeconds(1));
    }

    /**
     * Les Makefiles appellent parfois leurs outils en relatif ("./split ...") : on crée dans le
     * répertoire de travail un lien symbolique vers chaque exécutable du répertoire d'outils.
     * (Les fichiers de données, eux, sont toujours transférés par le maître.)
     */
    private static void linkTools(Path toolsDir, Path workDir) throws IOException {
        if (toolsDir == null || !Files.isDirectory(toolsDir)) {
            return;
        }
        try (var files = Files.list(toolsDir)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                Path link = workDir.resolve(f.getFileName());
                if (Files.isRegularFile(f) && Files.isExecutable(f) && !Files.exists(link, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                    try {
                        Files.createSymbolicLink(link, f.toAbsolutePath());
                    } catch (UnsupportedOperationException | IOException e) {
                        // système sans liens symboliques : les outils restent accessibles via le PATH
                    }
                }
            }
        }
    }

    private void register() {
        masterGuess.tell(new RegisterWorker(getContext().getSelf(), s.host(), s.slots()));
    }

    @Override
    public Receive<WorkerCommand> createReceive() {
        return newReceiveBuilder()
                .onMessage(RetryRegister.class, m -> {
                    if (!registered) {
                        register();
                    }
                    return this;
                })
                .onMessage(Registered.class, this::onRegistered)
                .onMessage(FileChunk.class, this::onFileChunk)
                .onMessage(ExecuteTask.class, this::onExecute)
                .onMessage(CommandFinished.class, this::onFinished)
                .onMessage(Shutdown.class, m -> {
                    getContext().getLog().info("arrêt demandé par le maître : {}", m.reason());
                    return Behaviors.stopped();
                })
                .onMessage(MasterLost.class, m -> {
                    getContext().getLog().error("maître injoignable : arrêt");
                    return Behaviors.stopped();
                })
                .build();
    }

    private Behavior<WorkerCommand> onRegistered(Registered m) {
        if (!registered) {
            registered = true;
            timers.cancel("register");
            // si le maître disparaît (fin ou crash), le worker s'arrête aussi
            getContext().watchWith(m.master(), new MasterLost());
        }
        return this;
    }

    private Behavior<WorkerCommand> onFileChunk(FileChunk c) {
        try {
            receiver.accept(c);
        } catch (IOException e) {
            getContext().getLog().error("réception de {} impossible : {}", c.name(), e.toString());
        }
        return this;
    }

    private Behavior<WorkerCommand> onExecute(ExecuteTask t) {
        Path log = logDir.resolve(t.target().replace('/', '_') + ".log");
        CompletableFuture<ProcessLauncher.Result> f = CompletableFuture.supplyAsync(() -> {
            try {
                Files.deleteIfExists(log);
                return launcher.run(t.commands(), log);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, blocking);
        getContext().pipeToSelf(f, (res, err) -> new CommandFinished(t, res, err));
        return this;
    }

    private Behavior<WorkerCommand> onFinished(CommandFinished m) {
        ExecuteTask t = m.task();
        ActorRef<MasterCommand> master = t.replyTo();
        if (m.error() != null) {
            master.tell(new TaskFailed(t.target(), s.host(), -1, m.error().toString()));
            return this;
        }
        ProcessLauncher.Result r = m.result();
        if (!r.ok()) {
            master.tell(new TaskFailed(t.target(), s.host(), r.exitCode(), r.outputTail()));
            return this;
        }
        Path out = s.workDir().resolve(t.target());
        long size = 0;
        boolean produced = Files.isRegularFile(out);
        if (produced) {
            try {
                // recueil du résultat : la cible revient au maître (les morceaux précèdent TaskDone)
                size = FileTransfer.send(out, t.target(), master, s.chunkSize());
            } catch (IOException e) {
                master.tell(new TaskFailed(t.target(), s.host(), -2, "lecture de la cible : " + e));
                return this;
            }
        }
        master.tell(new TaskDone(t.target(), s.host(), r.durationNs(), produced, size));
        return this;
    }
}

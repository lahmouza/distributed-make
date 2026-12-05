package fr.ensimag.sysd.launcher;

import fr.ensimag.sysd.dist.Protocol.ExecuteTask;
import fr.ensimag.sysd.dist.Protocol.MasterCommand;
import fr.ensimag.sysd.dist.Protocol.RegisterWorker;
import fr.ensimag.sysd.dist.Protocol.Registered;
import fr.ensimag.sysd.dist.Protocol.Shutdown;
import fr.ensimag.sysd.dist.Protocol.TaskDone;
import fr.ensimag.sysd.dist.Protocol.TaskFailed;
import fr.ensimag.sysd.dist.Protocol.WorkerCommand;
import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Performance brute du lanceur de processus DISTANT : joue le rôle d'un maître minimal,
 * attend l'inscription d'un MakeWorker sur une autre machine puis lui fait exécuter
 * {@code reps} fois la commande, séquentiellement (une seule commande en vol).
 * <p>
 * Pour chaque exécution on enregistre :
 * <ul>
 *   <li>total_ns : temps vu du maître (envoi ExecuteTask -> réception TaskDone) ;</li>
 *   <li>exec_ns  : temps de fork+exec+wait mesuré sur le worker.</li>
 * </ul>
 * total - exec = surcoût intergiciel (≈ RTT de petits messages + traitement acteurs).
 */
public final class RemoteLauncherBench extends AbstractBehavior<MasterCommand> {

    public static Behavior<MasterCommand> create(String cmd, int warmup, int reps, Path csv, AtomicInteger exit) {
        return Behaviors.setup(ctx -> new RemoteLauncherBench(ctx, cmd, warmup, reps, csv, exit));
    }

    private final String cmd;
    private final int warmup;
    private final int reps;
    private final PrintWriter out;
    private final AtomicInteger exit;
    private ActorRef<WorkerCommand> worker;
    private String workerHost;
    private int i;
    private long t1;

    private RemoteLauncherBench(ActorContext<MasterCommand> ctx, String cmd, int warmup, int reps, Path csv,
                                AtomicInteger exit) throws IOException {
        super(ctx);
        this.cmd = cmd;
        this.warmup = warmup;
        this.reps = reps;
        this.exit = exit;
        Path parent = csv.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        boolean header = !Files.exists(csv) || Files.size(csv) == 0;
        this.out = new PrintWriter(Files.newBufferedWriter(csv, java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.APPEND));
        if (header) {
            out.println("mode,host,cmd,rep,total_ns,exec_ns");
        }
        ctx.getLog().info("bench lanceur distant : attente d'un worker...");
    }

    @Override
    public Receive<MasterCommand> createReceive() {
        return newReceiveBuilder()
                .onMessage(RegisterWorker.class, this::onRegister)
                .onMessage(TaskDone.class, this::onDone)
                .onMessage(TaskFailed.class, m -> {
                    getContext().getLog().error("échec de la commande : {}", m.output());
                    exit.set(2);
                    return stop();
                })
                .build();
    }

    private Behavior<MasterCommand> onRegister(RegisterWorker m) {
        m.worker().tell(new Registered(getContext().getSelf()));
        if (worker == null) {
            worker = m.worker();
            workerHost = m.host();
            next();
        }
        return this;
    }

    private void next() {
        t1 = System.nanoTime();
        worker.tell(new ExecuteTask("bench-" + i, List.of(cmd), getContext().getSelf()));
    }

    private Behavior<MasterCommand> onDone(TaskDone m) {
        long total = System.nanoTime() - t1;
        if (i >= warmup) {
            out.printf(Locale.ROOT, "remote,%s,\"%s\",%d,%d,%d%n", workerHost, cmd, i - warmup, total, m.execNs());
        }
        i++;
        if (i < warmup + reps) {
            next();
            return this;
        }
        exit.set(0);
        return stop();
    }

    private Behavior<MasterCommand> stop() {
        out.close();
        if (worker != null) {
            worker.tell(new Shutdown("fin du benchmark"));
        }
        return Behaviors.stopped();
    }

    /** Version locale (sans réseau) : coût de fork+exec+wait d'un processus. */
    public static void runLocal(String cmd, int warmup, int reps, Path csv) throws Exception {
        ProcessLauncher l = new ProcessLauncher(Path.of("."), null);
        Path parent = csv.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        boolean header = !Files.exists(csv) || Files.size(csv) == 0;
        Path devnull = Files.createTempFile("sysd-launch", ".log");
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(csv, java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.APPEND))) {
            if (header) {
                out.println("mode,host,cmd,rep,total_ns,exec_ns");
            }
            String host = java.net.InetAddress.getLocalHost().getHostName();
            for (int i = 0; i < warmup + reps; i++) {
                ProcessLauncher.Result r = l.run(List.of(cmd), devnull);
                if (!r.ok()) {
                    throw new IllegalStateException("la commande '" + cmd + "' a échoué : " + r.outputTail());
                }
                if (i >= warmup) {
                    out.printf(Locale.ROOT, "local,%s,\"%s\",%d,%d,%d%n", host, cmd, i - warmup, r.durationNs(),
                            r.durationNs());
                }
            }
        } finally {
            Files.deleteIfExists(devnull);
        }
    }
}

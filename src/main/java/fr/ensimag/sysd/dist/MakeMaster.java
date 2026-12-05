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
import fr.ensimag.sysd.make.TaskGraph;
import fr.ensimag.sysd.make.TaskGraph.Task;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Processus maître du make distribué.
 * <ul>
 *   <li><b>Ordonnancement par liste, dynamique et centralisé</b> : une file de tâches prêtes
 *       (tous les prédécesseurs terminés) triée par priorité bottom-level ; dès qu'un
 *       cœur (slot) d'un worker se libère, on lui donne la tâche prête la plus prioritaire.</li>
 *   <li><b>Données</b> : le maître est le dépôt de référence des fichiers. Il envoie à un
 *       worker les entrées qui lui manquent (il mémorise ce que chaque worker possède déjà :
 *       pas de renvoi inutile) et récupère chaque fichier cible produit.</li>
 *   <li><b>Localité</b> : parmi les workers libres, on préfère celui qui possède déjà le
 *       plus d'octets d'entrées de la tâche.</li>
 *   <li><b>Terminaison</b> : le maître connaît le nombre total de tâches ; quand toutes
 *       sont terminées, il envoie Shutdown à chaque worker et s'arrête.</li>
 *   <li><b>Pannes</b> : comme autorisé par le sujet, la perte d'un worker ou l'échec d'une
 *       commande arrête tout (l'utilisateur relance).</li>
 * </ul>
 */
public final class MakeMaster extends AbstractBehavior<MasterCommand> {

    /** Paramètres du maître. */
    public record Settings(TaskGraph graph, Path sourceDir, Path outDir, int expectedWorkers,
                           int chunkSize, Path resultsDir, AtomicInteger exitCode) {
    }

    /** Message interne : un worker surveillé a disparu. */
    private record WorkerTerminated(ActorRef<WorkerCommand> worker) implements MasterCommand {
    }

    private static final class WorkerState {
        final String host;
        final int slots;
        int running;
        final Set<String> files = new HashSet<>();

        WorkerState(String host, int slots) {
            this.host = host;
            this.slots = slots;
        }

        int free() {
            return slots - running;
        }
    }

    private record Running(ActorRef<WorkerCommand> worker, long dispatchNs, long bytesIn) {
    }

    public static Behavior<MasterCommand> create(Settings s) {
        return Behaviors.setup(ctx -> new MakeMaster(ctx, s));
    }

    private final Settings s;
    private final Map<ActorRef<WorkerCommand>, WorkerState> workers = new LinkedHashMap<>();
    private final Map<Task, Integer> remainingPreds = new HashMap<>();
    private final PriorityQueue<Task> ready;
    private final Map<String, Running> running = new HashMap<>();
    private final Map<String, Long> sizeCache = new HashMap<>();
    private final FileTransfer.Receiver receiver;
    private final PrintWriter taskLog;
    private boolean started;
    private long t0;
    private int done;
    private long bytesSent;
    private long bytesReceived;
    private long seq;
    private final Map<Task, Long> readyOrder = new HashMap<>();

    private MakeMaster(ActorContext<MasterCommand> ctx, Settings s) throws IOException {
        super(ctx);
        this.s = s;
        Files.createDirectories(s.outDir());
        Files.createDirectories(s.resultsDir());
        this.receiver = new FileTransfer.Receiver(s.outDir());
        // priorité : bottom-level décroissant, puis ordre d'arrivée (FIFO)
        this.ready = new PriorityQueue<>(Comparator
                .comparingInt((Task t) -> -t.bottomLevel)
                .thenComparingLong(t -> readyOrder.getOrDefault(t, 0L)));
        this.taskLog = new PrintWriter(Files.newBufferedWriter(s.resultsDir().resolve("tasks.csv")));
        taskLog.println("target,host,dispatch_s,done_s,exec_s,bytes_in,bytes_out");
        for (Task t : s.graph().tasks().values()) {
            remainingPreds.put(t, t.predecessors.size());
        }
        ctx.getLog().info("maître prêt : {} tâches, but '{}', attente de {} worker(s)",
                s.graph().size(), s.graph().goal().target(), s.expectedWorkers());
    }

    @Override
    public Receive<MasterCommand> createReceive() {
        return newReceiveBuilder()
                .onMessage(RegisterWorker.class, this::onRegister)
                .onMessage(FileChunk.class, this::onFileChunk)
                .onMessage(TaskDone.class, this::onTaskDone)
                .onMessage(TaskFailed.class, this::onTaskFailed)
                .onMessage(WorkerTerminated.class, this::onWorkerTerminated)
                .build();
    }

    // ------------------------------------------------------------------ inscription

    private Behavior<MasterCommand> onRegister(RegisterWorker m) {
        // l'inscription est répétée par le worker tant qu'il n'a pas reçu Registered
        m.worker().tell(new Registered(getContext().getSelf()));
        if (workers.containsKey(m.worker())) {
            return this;
        }
        workers.put(m.worker(), new WorkerState(m.host(), m.slots()));
        getContext().watchWith(m.worker(), new WorkerTerminated(m.worker()));
        getContext().getLog().info("worker {} inscrit ({} slots) : {}/{}", m.host(), m.slots(),
                workers.size(), s.expectedWorkers());
        if (!started && workers.size() >= s.expectedWorkers()) {
            started = true;
            t0 = System.nanoTime();
            int totalSlots = workers.values().stream().mapToInt(w -> w.slots).sum();
            getContext().getLog().info("début de l'exécution : {} workers, {} slots", workers.size(), totalSlots);
            for (Task t : s.graph().tasks().values()) {
                if (t.predecessors.isEmpty()) {
                    makeReady(t);
                }
            }
            return dispatchAndCheck();
        }
        if (started) {
            return dispatchAndCheck(); // worker arrivé en retard : il reçoit du travail aussi
        }
        return this;
    }

    // ------------------------------------------------------------------ ordonnancement

    private void makeReady(Task t) {
        readyOrder.put(t, seq++);
        ready.add(t);
    }

    /** Distribue les tâches prêtes sur les slots libres (ordonnancement par liste). */
    private Behavior<MasterCommand> dispatchAndCheck() {
        while (!ready.isEmpty()) {
            Task t = ready.peek();
            if (t.isPhony()) {
                // règle sans commande (ex. "all: c") : rien à exécuter, terminée sur le maître
                ready.poll();
                completed(t);
                continue;
            }
            ActorRef<WorkerCommand> w = chooseWorker(t);
            if (w == null) {
                break; // aucun slot libre : on attendra un TaskDone
            }
            ready.poll();
            try {
                send(t, w);
            } catch (IOException e) {
                getContext().getLog().error("impossible d'envoyer les entrées de {} : {}", t.target(), e.toString());
                return abort(3, "erreur d'E/S sur le maître");
            }
        }
        if (done == s.graph().size()) {
            return finish();
        }
        return this;
    }

    private List<String> inputsOf(Task t) {
        List<String> in = new ArrayList<>(t.sourceFiles);
        for (Task p : t.predecessors) {
            if (!p.isPhony()) {
                in.add(p.target());
            }
        }
        return in;
    }

    /** Worker libre possédant le plus d'octets d'entrées de t (localité) ; à égalité, le plus libre. */
    private ActorRef<WorkerCommand> chooseWorker(Task t) {
        ActorRef<WorkerCommand> best = null;
        long bestLocal = -1;
        int bestFree = -1;
        List<String> inputs = inputsOf(t);
        for (Map.Entry<ActorRef<WorkerCommand>, WorkerState> e : workers.entrySet()) {
            WorkerState ws = e.getValue();
            if (ws.free() <= 0) {
                continue;
            }
            long local = 0;
            for (String f : inputs) {
                if (ws.files.contains(f)) {
                    local += sizeOf(f);
                }
            }
            if (local > bestLocal || (local == bestLocal && ws.free() > bestFree)) {
                best = e.getKey();
                bestLocal = local;
                bestFree = ws.free();
            }
        }
        return best;
    }

    private Path locate(String name) {
        Path produced = s.outDir().resolve(name);
        return Files.exists(produced) ? produced : s.sourceDir().resolve(name);
    }

    private long sizeOf(String name) {
        return sizeCache.computeIfAbsent(name, n -> {
            try {
                return Files.size(locate(n));
            } catch (IOException e) {
                return 0L;
            }
        });
    }

    private void send(Task t, ActorRef<WorkerCommand> w) throws IOException {
        WorkerState ws = workers.get(w);
        long sent = 0;
        for (String f : inputsOf(t)) {
            if (ws.files.contains(f)) {
                continue;
            }
            Path p = locate(f);
            if (!Files.exists(p)) {
                continue; // cible d'une règle qui ne produit pas de fichier : rien à transférer
            }
            sent += FileTransfer.send(p, f, w, s.chunkSize());
            ws.files.add(f);
        }
        bytesSent += sent;
        ws.running++;
        running.put(t.target(), new Running(w, System.nanoTime(), sent));
        w.tell(new ExecuteTask(t.target(), t.rule.commands(), getContext().getSelf()));
    }

    private void completed(Task t) {
        done++;
        for (Task succ : t.successors) {
            int left = remainingPreds.merge(succ, -1, Integer::sum);
            if (left == 0) {
                makeReady(succ);
            }
        }
    }

    // ------------------------------------------------------------------ retours des workers

    private Behavior<MasterCommand> onFileChunk(FileChunk c) {
        try {
            receiver.accept(c);
            bytesReceived += c.data().length;
            sizeCache.remove(c.name());
        } catch (IOException e) {
            getContext().getLog().error("écriture de {} impossible : {}", c.name(), e.toString());
            return abort(3, "erreur d'E/S sur le maître");
        }
        return this;
    }

    private Behavior<MasterCommand> onTaskDone(TaskDone m) {
        Running r = running.remove(m.target());
        Task t = s.graph().tasks().get(m.target());
        if (r == null || t == null) {
            getContext().getLog().warn("TaskDone inattendu pour {}", m.target());
            return this;
        }
        WorkerState ws = workers.get(r.worker());
        if (ws != null) {
            ws.running--;
            if (m.producedTarget()) {
                ws.files.add(m.target());
            }
        }
        long now = System.nanoTime();
        taskLog.printf("%s,%s,%.6f,%.6f,%.6f,%d,%d%n", m.target(), m.host(),
                (r.dispatchNs() - t0) / 1e9, (now - t0) / 1e9, m.execNs() / 1e9, r.bytesIn(), m.targetSize());
        completed(t);
        return dispatchAndCheck();
    }

    private Behavior<MasterCommand> onTaskFailed(TaskFailed m) {
        getContext().getLog().error("*** la cible '{}' a échoué sur {} (code {}) :\n{}",
                m.target(), m.host(), m.exitCode(), m.output());
        return abort(2, "échec de " + m.target());
    }

    private Behavior<MasterCommand> onWorkerTerminated(WorkerTerminated m) {
        WorkerState ws = workers.remove(m.worker());
        getContext().getLog().error("worker {} perdu", ws == null ? "?" : ws.host);
        return abort(4, "worker perdu");
    }

    // ------------------------------------------------------------------ fin

    private Behavior<MasterCommand> finish() {
        double makespan = (System.nanoTime() - t0) / 1e9;
        int totalSlots = workers.values().stream().mapToInt(w -> w.slots).sum();
        String line = String.format(java.util.Locale.ROOT,
                "RESULT dist-make tasks=%d workers=%d slots=%d makespan_s=%.6f bytes_sent=%d bytes_received=%d",
                s.graph().size(), workers.size(), totalSlots, makespan, bytesSent, bytesReceived);
        System.out.println(line);
        getContext().getLog().info("terminé : {}", line);
        taskLog.close();
        s.exitCode().set(0);
        for (ActorRef<WorkerCommand> w : workers.keySet()) {
            getContext().unwatch(w);
            w.tell(new Shutdown("terminé"));
        }
        return Behaviors.stopped(); // arrêt du gardien = arrêt de l'ActorSystem
    }

    private Behavior<MasterCommand> abort(int code, String reason) {
        taskLog.close();
        receiver.closeAll();
        s.exitCode().set(code);
        for (ActorRef<WorkerCommand> w : workers.keySet()) {
            getContext().unwatch(w);
            w.tell(new Shutdown(reason));
        }
        return Behaviors.stopped();
    }
}

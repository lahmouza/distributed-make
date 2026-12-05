package fr.ensimag.sysd.bench;

import fr.ensimag.sysd.common.CborSerializable;
import fr.ensimag.sysd.common.PekkoConfig;
import org.apache.pekko.actor.typed.ActorRef;
import org.apache.pekko.actor.typed.ActorRefResolver;
import org.apache.pekko.actor.typed.Behavior;
import org.apache.pekko.actor.typed.javadsl.AbstractBehavior;
import org.apache.pekko.actor.typed.javadsl.ActorContext;
import org.apache.pekko.actor.typed.javadsl.Behaviors;
import org.apache.pekko.actor.typed.javadsl.Receive;
import org.apache.pekko.actor.typed.javadsl.TimerScheduler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Ping-pong de taille variable (planning, avant séance 2) :
 * <pre>
 *   A (ping) : t1 ; envoie N octets -> B
 *   B (pong) : après réception COMPLÈTE des N octets, renvoie 1 octet -> A
 *   A        : à la réception, t2.   T(N) = t2 - t1
 * </pre>
 * Modèle affine : T(1) = RTT ≈ 2 x latence ; débit(N) = N / (T(N) - RTT).
 * <p>
 * Mode "file" : A lit le fichier de N octets sur disque pendant l'envoi et B l'écrit
 * sur disque avant de répondre : c'est exactement le chemin de données du make distribué.
 * <p>
 * Les N octets sont découpés en morceaux de {@code chunk} octets, exactement comme
 * FileTransfer dans le make : les mesures calibrent donc directement le modèle du make.
 */
public final class PingPong {
    private PingPong() {
    }

    // ------------------------------------------------------------------ protocole

    public interface PongCommand extends CborSerializable {
    }

    public interface PingCommand extends CborSerializable {
    }

    /** Morceau index/count du message id ; replyTo n'est renseigné que sur le dernier morceau. */
    public record Data(long id, int index, int count, byte[] payload, boolean toFile, ActorRef<PingCommand> replyTo)
            implements PongCommand {
    }

    public record Stop(String reason) implements PongCommand {
    }

    /** Réponse de taille 1 octet. */
    public record Ack(long id, byte[] payload) implements PingCommand {
    }

    private record Probe() implements PingCommand {
    }

    private static final long PROBE_ID = -1;
    private static final byte[] ONE_BYTE = new byte[]{42};

    // ------------------------------------------------------------------ pong (B)

    public static Behavior<PongCommand> pong(Path dir) {
        return Behaviors.setup(ctx -> {
            Files.createDirectories(dir);
            Map<Long, OutputStream> open = new HashMap<>();
            ctx.getLog().info("pong prêt, écritures dans {}", dir);
            return Behaviors.receive(PongCommand.class)
                    .onMessage(Data.class, d -> {
                        if (d.toFile()) {
                            OutputStream out = open.get(d.id());
                            if (out == null) {
                                out = Files.newOutputStream(dir.resolve("pingpong_recv.bin"),
                                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                                        StandardOpenOption.WRITE);
                                open.put(d.id(), out);
                            }
                            out.write(d.payload());
                            if (d.index() == d.count() - 1) {
                                out.close();
                                open.remove(d.id());
                            }
                        }
                        if (d.index() == d.count() - 1) {
                            d.replyTo().tell(new Ack(d.id(), ONE_BYTE));
                        }
                        return Behaviors.same();
                    })
                    .onMessage(Stop.class, s -> {
                        ctx.getLog().info("pong arrêté : {}", s.reason());
                        return Behaviors.stopped();
                    })
                    .build();
        });
    }

    // ------------------------------------------------------------------ ping (A)

    public record PingSettings(String peerHostPort, List<Long> sizes, int warmup, int reps, int chunk,
                               boolean fileMode, Path srcDir, Path csv, AtomicInteger exitCode) {
    }

    public static Behavior<PingCommand> ping(PingSettings s) {
        return Behaviors.setup(ctx -> Behaviors.withTimers(timers -> new Ping(ctx, timers, s)));
    }

    private static final class Ping extends AbstractBehavior<PingCommand> {
        private final PingSettings s;
        private final TimerScheduler<PingCommand> timers;
        private final ActorRef<PongCommand> pong;
        private final PrintWriter out;
        private final String srcHost;
        private final Random rnd = new Random(1234);

        private boolean connected;
        /** Plan d'exécution : indices de taille ; les {@code warmup} premiers ne sont pas enregistrés. */
        private final List<Integer> plan = new java.util.ArrayList<>();
        private final Map<Integer, Integer> repCount = new HashMap<>();
        private int step;
        private int sizeIdx;
        private long nextId;
        private long currentId;
        private long t1;
        // mode mémoire : morceaux pré-alloués pour CHAQUE taille (hors chronométrage)
        private final Map<Integer, byte[][]> chunks = new HashMap<>();
        private final Map<Integer, Path> srcFiles = new HashMap<>();

        Ping(ActorContext<PingCommand> ctx, TimerScheduler<PingCommand> timers, PingSettings s) throws IOException {
            super(ctx);
            this.s = s;
            this.timers = timers;
            this.pong = ActorRefResolver.get(ctx.getSystem()).resolveActorRef(PekkoConfig.guardianPath(s.peerHostPort()));
            this.srcHost = InetAddress.getLocalHost().getHostName();
            Path parent = s.csv().toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            boolean header = !Files.exists(s.csv()) || Files.size(s.csv()) == 0;
            this.out = new PrintWriter(Files.newBufferedWriter(s.csv(), StandardOpenOption.CREATE, StandardOpenOption.APPEND));
            if (header) {
                out.println("mode,src,dst,size,chunk,rep,rtt_ns");
            }
            // 1) échauffement GLOBAL (JIT, connexion TCP, tampons Artery) : on parcourt toutes les
            //    tailles en boucle, sans rien enregistrer ;
            // 2) mesures dans un ordre ALÉATOIRE (graine fixe => reproductible) : un effet
            //    temporel résiduel n'est plus corrélé à la taille.
            int n = s.sizes().size();
            for (int i = 0; i < s.warmup(); i++) {
                plan.add(i % n);
            }
            List<Integer> measured = new java.util.ArrayList<>();
            for (int i = 0; i < n; i++) {
                for (int r = 0; r < s.reps(); r++) {
                    measured.add(i);
                }
            }
            java.util.Collections.shuffle(measured, new Random(42));
            plan.addAll(measured);
            for (int i = 0; i < n; i++) {
                prepareSize(i);
            }
            // sonde jusqu'à ce que le pong réponde (il peut démarrer après nous)
            ctx.getSelf().tell(new Probe());
            timers.startTimerWithFixedDelay("probe", new Probe(), Duration.ofMillis(500));
        }

        @Override
        public Receive<PingCommand> createReceive() {
            return newReceiveBuilder()
                    .onMessage(Probe.class, p -> {
                        if (!connected) {
                            pong.tell(new Data(PROBE_ID, 0, 1, ONE_BYTE, false, getContext().getSelf()));
                        }
                        return this;
                    })
                    .onMessage(Ack.class, this::onAck)
                    .build();
        }

        private Behavior<PingCommand> onAck(Ack a) throws IOException {
            if (a.id() == PROBE_ID) {
                if (!connected) {
                    connected = true;
                    timers.cancel("probe");
                    getContext().getLog().info("connecté à {} : {} échanges d'échauffement puis {} tailles x {} mesures (ordre aléatoire)",
                            s.peerHostPort(), s.warmup(), s.sizes().size(), s.reps());
                    sendOne();
                }
                return this;
            }
            if (a.id() != currentId) {
                return this;
            }
            long t2 = System.nanoTime();
            if (step >= s.warmup()) {
                long size = s.sizes().get(sizeIdx);
                int rep = repCount.merge(sizeIdx, 1, Integer::sum) - 1;
                out.printf(Locale.ROOT, "%s,%s,%s,%d,%d,%d,%d%n", s.fileMode() ? "file" : "mem", srcHost,
                        s.peerHostPort(), size, s.chunk(), rep, t2 - t1);
            }
            step++;
            if (step >= plan.size()) {
                out.close();
                pong.tell(new Stop("fin des mesures"));
                s.exitCode().set(0);
                getContext().getLog().info("mesures terminées -> {}", s.csv());
                return Behaviors.stopped();
            }
            sendOne();
            return this;
        }

        private int chunkCount(long size) {
            return (int) Math.max(1, (size + s.chunk() - 1) / s.chunk());
        }

        /** Hors chronométrage : allocation des tampons ou création du fichier source de la taille i. */
        private void prepareSize(int i) throws IOException {
            long size = s.sizes().get(i);
            int count = chunkCount(size);
            if (s.fileMode()) {
                Files.createDirectories(s.srcDir());
                Path srcFile = s.srcDir().resolve("pingpong_src_" + size + ".bin");
                if (!Files.exists(srcFile) || Files.size(srcFile) != size) {
                    try (OutputStream o = Files.newOutputStream(srcFile)) {
                        byte[] buf = new byte[(int) Math.min(size, 1 << 20)];
                        long left = size;
                        while (left > 0) {
                            rnd.nextBytes(buf);
                            int k = (int) Math.min(buf.length, left);
                            o.write(buf, 0, k);
                            left -= k;
                        }
                    }
                }
                srcFiles.put(i, srcFile);
            } else {
                byte[] full = new byte[(int) Math.min(size, s.chunk())];
                rnd.nextBytes(full);
                long lastLen = size - (long) (count - 1) * s.chunk();
                byte[] last = lastLen == full.length ? full : new byte[(int) lastLen];
                chunks.put(i, new byte[][]{full, last});
            }
        }

        private void sendOne() throws IOException {
            sizeIdx = plan.get(step);
            long size = s.sizes().get(sizeIdx);
            int count = chunkCount(size);
            Path srcFile = srcFiles.get(sizeIdx);
            byte[][] ch = chunks.get(sizeIdx);
            currentId = nextId++;
            ActorRef<PingCommand> self = getContext().getSelf();
            t1 = System.nanoTime();
            if (s.fileMode()) {
                try (InputStream in = Files.newInputStream(srcFile)) {
                    for (int i = 0; i < count; i++) {
                        int len = (int) Math.min(s.chunk(), size - (long) i * s.chunk());
                        byte[] buf = in.readNBytes(len);
                        boolean last = i == count - 1;
                        pong.tell(new Data(currentId, i, count, buf, true, last ? self : null));
                    }
                }
            } else {
                for (int i = 0; i < count; i++) {
                    boolean last = i == count - 1;
                    // le même tableau peut être envoyé plusieurs fois : il n'est jamais modifié
                    pong.tell(new Data(currentId, i, count, last ? ch[1] : ch[0], false, last ? self : null));
                }
            }
        }
    }
}

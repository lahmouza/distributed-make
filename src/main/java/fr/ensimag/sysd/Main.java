package fr.ensimag.sysd;

import fr.ensimag.sysd.bench.PingPong;
import fr.ensimag.sysd.common.Args;
import fr.ensimag.sysd.common.PekkoConfig;
import fr.ensimag.sysd.dist.FileTransfer;
import fr.ensimag.sysd.dist.MakeMaster;
import fr.ensimag.sysd.dist.MakeWorker;
import fr.ensimag.sysd.launcher.RemoteLauncherBench;
import fr.ensimag.sysd.make.MakefileParser;
import fr.ensimag.sysd.make.SequentialMake;
import fr.ensimag.sysd.make.TaskGraph;
import org.apache.pekko.actor.typed.ActorSystem;
import org.apache.pekko.actor.typed.Behavior;

import java.net.InetAddress;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Point d'entrée : java -jar sysd-make.jar &lt;commande&gt; [options]
 */
public final class Main {

    private static final String USAGE = """
            usage : java -jar sysd-make.jar <commande> [options]

              seq-make  -f Makefile [cible] [--dry-run]
                  make séquentiel local (référence).

              master    -f Makefile [--target T] --workers K [--host IP] [--port 25520]
                        [--outdir DIR] [--results DIR] [--chunk OCTETS]
              worker    --master IP:PORT [--host IP] [--port 25521] [--slots NB_COEURS]
                        [--workdir /tmp/sysd-work] [--tools DIR_EXECUTABLES] [--chunk OCTETS]
                  make distribué : 1 maître + K workers.

              pong      [--host IP] [--port 25530] [--dir /tmp/sysd-pong]
              ping      --peer IP:PORT [--host IP] [--port 25531] --sizes 1:67108864:x2
                        [--warmup 500] [--reps 30] [--chunk 1048576] [--file --srcdir DIR] --out FICHIER.csv
                  ping-pong de taille variable (mémoire, ou fichier avec --file).

              launch-local   [--cmd true] [--warmup 5] [--reps 100] --out FICHIER.csv
              launch-remote  [--host IP] [--port 25540] [--cmd true] [--warmup 5] [--reps 100] --out FICHIER.csv
                  (lancer ensuite un 'worker --master IP:25540' sur une autre machine)
                  performance brute du lanceur de processus.
            """;

    private Main() {
    }

    public static void main(String[] argv) throws Exception {
        Locale.setDefault(Locale.ROOT); // points décimaux dans les CSV
        if (argv.length == 0) {
            System.err.print(USAGE);
            System.exit(1);
        }
        Args a = new Args(argv, 1);
        int code;
        switch (argv[0]) {
            case "seq-make" -> code = SequentialMake.run(Path.of(a.get("file", "Makefile")),
                    a.positional().isEmpty() ? null : a.positional().get(0), a.flag("dry-run"));
            case "master" -> code = master(a);
            case "worker" -> code = worker(a);
            case "pong" -> code = runSystem(PingPong.pong(Path.of(a.get("dir", tmp("sysd-pong")))),
                    a, 25530, new AtomicInteger(0));
            case "ping" -> code = ping(a);
            case "launch-local" -> {
                RemoteLauncherBench.runLocal(a.get("cmd", "true"), a.getInt("warmup", 5), a.getInt("reps", 100),
                        Path.of(a.require("out")));
                code = 0;
            }
            case "launch-remote" -> {
                AtomicInteger exit = new AtomicInteger(1);
                code = runSystem(RemoteLauncherBench.create(a.get("cmd", "true"), a.getInt("warmup", 5),
                        a.getInt("reps", 100), Path.of(a.require("out")), exit), a, 25540, exit);
            }
            default -> {
                System.err.print(USAGE);
                code = 1;
            }
        }
        System.exit(code);
    }

    private static String tmp(String name) {
        return Path.of(System.getProperty("java.io.tmpdir"), name).toString();
    }

    private static String defaultHost() throws Exception {
        return InetAddress.getLocalHost().getHostAddress();
    }

    /** Démarre un ActorSystem dont le gardien est {@code behavior}, attend sa fin, renvoie le code de sortie. */
    private static <T> int runSystem(Behavior<T> behavior, Args a, int defaultPort, AtomicInteger exit)
            throws Exception {
        String host = a.get("host", defaultHost());
        int port = a.getInt("port", defaultPort);
        ActorSystem<T> system = ActorSystem.create(behavior, PekkoConfig.SYSTEM_NAME, PekkoConfig.forNode(host, port));
        system.getWhenTerminated().toCompletableFuture().get(a.getInt("timeout-s", 24 * 3600), TimeUnit.SECONDS);
        return exit.get();
    }

    private static int master(Args a) throws Exception {
        Path makefile = Path.of(a.get("file", "Makefile")).toAbsolutePath();
        Path srcDir = makefile.getParent();
        MakefileParser.Makefile mf = MakefileParser.parse(makefile);
        TaskGraph graph = TaskGraph.build(mf, a.get("target", null), srcDir);
        AtomicInteger exit = new AtomicInteger(1);
        MakeMaster.Settings s = new MakeMaster.Settings(graph, srcDir,
                Path.of(a.get("outdir", srcDir.toString())).toAbsolutePath(),
                a.getInt("workers", 1), a.getInt("chunk", FileTransfer.DEFAULT_CHUNK),
                Path.of(a.get("results", ".")).toAbsolutePath(), exit);
        return runSystem(MakeMaster.create(s), a, 25520, exit);
    }

    private static int worker(Args a) throws Exception {
        String host = a.get("host", defaultHost());
        int slots = a.getInt("slots", Runtime.getRuntime().availableProcessors());
        String tools = a.get("tools", null);
        MakeWorker.Settings s = new MakeWorker.Settings(a.require("master"), host, slots,
                Path.of(a.get("workdir", tmp("sysd-work"))).toAbsolutePath(),
                tools == null ? null : Path.of(tools).toAbsolutePath(),
                a.getInt("chunk", FileTransfer.DEFAULT_CHUNK));
        return runSystem(MakeWorker.create(s), a, 25521, new AtomicInteger(0));
    }

    private static int ping(Args a) throws Exception {
        AtomicInteger exit = new AtomicInteger(1);
        PingPong.PingSettings s = new PingPong.PingSettings(a.require("peer"),
                Args.parseSizes(a.get("sizes", "1:67108864:x2")), a.getInt("warmup", 500), a.getInt("reps", 30),
                a.getInt("chunk", FileTransfer.DEFAULT_CHUNK), a.flag("file"),
                Path.of(a.get("srcdir", tmp("sysd-ping"))), Path.of(a.require("out")), exit);
        return runSystem(PingPong.ping(s), a, 25531, exit);
    }
}

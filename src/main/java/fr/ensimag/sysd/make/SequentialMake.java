package fr.ensimag.sysd.make;

import fr.ensimag.sysd.launcher.ProcessLauncher;

import java.nio.file.Path;
import java.util.List;

/**
 * Make séquentiel (référence du planning, séance 1->2) : parse, construit le graphe,
 * puis exécute les tâches dans un ordre topologique, une à la fois, en local.
 * Il sert aussi de référence T(1) pour le calcul d'accélération du make distribué.
 */
public final class SequentialMake {

    private SequentialMake() {
    }

    /** @return 0 si succès, code de retour de la commande en échec sinon */
    public static int run(Path makefile, String goal, boolean dryRun) throws Exception {
        Path dir = makefile.toAbsolutePath().getParent();
        long tParse = System.nanoTime();
        MakefileParser.Makefile mf = MakefileParser.parse(makefile);
        TaskGraph graph = TaskGraph.build(mf, goal, dir);
        List<TaskGraph.Task> order = graph.topologicalOrder();
        long tGraph = System.nanoTime();
        System.err.printf("[seq-make] %d règles, %d tâches pour '%s' (parse+graphe %.1f ms)%n",
                mf.rules().size(), graph.size(), graph.goal().target(), (tGraph - tParse) / 1e6);

        ProcessLauncher launcher = new ProcessLauncher(dir, dir);
        long t0 = System.nanoTime();
        for (TaskGraph.Task t : order) {
            for (String c : t.rule.commands()) {
                System.out.println(c);
            }
            if (dryRun || t.isPhony()) {
                continue;
            }
            ProcessLauncher.Result r = launcher.run(t.rule.commands(), null);
            if (!r.ok()) {
                System.err.printf("[seq-make] *** échec de '%s' (code %d)%n", t.target(), r.exitCode());
                return r.exitCode();
            }
        }
        double secs = (System.nanoTime() - t0) / 1e9;
        System.err.printf("[seq-make] terminé en %.3f s%n", secs);
        // ligne machine-lisible pour les scripts de mesure
        System.out.printf("RESULT seq-make tasks=%d makespan_s=%.6f%n", graph.size(), secs);
        return 0;
    }
}

package fr.ensimag.sysd.make;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Graphe de tâches (DAG) construit à partir du but demandé.
 * <p>
 * Une tâche = une règle atteignable depuis le but. Une dépendance sans règle est un
 * fichier source : il doit exister dans le répertoire du Makefile.
 * <p>
 * Pour l'ordonnancement par liste, chaque tâche reçoit une priorité "bottom-level" :
 * longueur du plus long chemin de la tâche jusqu'au but. Les tâches les plus "profondes"
 * sont sur le chemin critique et sont lancées en premier.
 * <p>
 * Comme pour "make -B", toutes les tâches atteignables sont (re)construites : c'est ce
 * qu'on veut pour mesurer des performances reproductibles.
 */
public final class TaskGraph {

    public static final class Task {
        public final Rule rule;
        /** Tâches dont celle-ci dépend (prédécesseurs). */
        public final List<Task> predecessors = new ArrayList<>();
        /** Tâches qui dépendent de celle-ci (successeurs). */
        public final List<Task> successors = new ArrayList<>();
        /** Dépendances qui sont des fichiers sources (sans règle). */
        public final List<String> sourceFiles = new ArrayList<>();
        /** Priorité bottom-level (but = 0). */
        public int bottomLevel;

        Task(Rule rule) {
            this.rule = rule;
        }

        public String target() {
            return rule.target();
        }

        public boolean isPhony() {
            return rule.commands().isEmpty();
        }

        @Override
        public String toString() {
            return rule.target();
        }
    }

    private final Map<String, Task> tasks;
    private final Task goal;

    private TaskGraph(Map<String, Task> tasks, Task goal) {
        this.tasks = tasks;
        this.goal = goal;
    }

    public Task goal() {
        return goal;
    }

    public Map<String, Task> tasks() {
        return Collections.unmodifiableMap(tasks);
    }

    public int size() {
        return tasks.size();
    }

    /** Ordre topologique (dépendances avant dépendants) : utilisé par le make séquentiel. */
    public List<Task> topologicalOrder() {
        List<Task> order = new ArrayList<>();
        Set<Task> seen = new HashSet<>();
        visitPostOrder(goal, seen, order);
        return order;
    }

    private static void visitPostOrder(Task t, Set<Task> seen, List<Task> out) {
        if (!seen.add(t)) {
            return;
        }
        for (Task p : t.predecessors) {
            visitPostOrder(p, seen, out);
        }
        out.add(t);
    }

    /**
     * @param baseDir répertoire où chercher les fichiers sources (null = pas de vérification)
     */
    public static TaskGraph build(MakefileParser.Makefile mf, String goalName, Path baseDir) {
        String goal = goalName != null ? goalName : mf.defaultGoal();
        Map<String, Task> tasks = new LinkedHashMap<>();
        Map<String, Integer> state = new HashMap<>(); // 1 = en cours de visite, 2 = terminé
        if (!mf.rules().containsKey(goal)) {
            throw new MakefileParser.ParseException("pas de règle pour fabriquer la cible '" + goal + "'");
        }
        Task g = visit(goal, mf, tasks, state, baseDir, new ArrayList<>());
        computeBottomLevels(tasks);
        return new TaskGraph(tasks, g);
    }

    private static Task visit(String name, MakefileParser.Makefile mf, Map<String, Task> tasks,
                              Map<String, Integer> state, Path baseDir, List<String> stack) {
        Integer s = state.get(name);
        if (s != null && s == 1) {
            throw new MakefileParser.ParseException("dépendance circulaire : " + String.join(" -> ", stack) + " -> " + name);
        }
        if (s != null) {
            return tasks.get(name);
        }
        state.put(name, 1);
        stack.add(name);
        Rule rule = mf.rules().get(name);
        Task t = new Task(rule);
        for (String dep : rule.dependencies()) {
            if (mf.rules().containsKey(dep)) {
                Task p = visit(dep, mf, tasks, state, baseDir, stack);
                if (!t.predecessors.contains(p)) {
                    t.predecessors.add(p);
                    p.successors.add(t);
                }
            } else {
                if (baseDir != null && !Files.exists(baseDir.resolve(dep))) {
                    throw new MakefileParser.ParseException(
                            "pas de règle pour fabriquer '" + dep + "', nécessaire pour '" + name + "'");
                }
                if (!t.sourceFiles.contains(dep)) {
                    t.sourceFiles.add(dep);
                }
            }
        }
        stack.remove(stack.size() - 1);
        state.put(name, 2);
        tasks.put(name, t);
        return t;
    }

    /** bottomLevel(t) = 0 si t est le but, sinon 1 + max(bottomLevel(successeurs)). */
    private static void computeBottomLevels(Map<String, Task> tasks) {
        // tasks est rempli en post-ordre (dépendances d'abord) : on le parcourt à l'envers,
        // ainsi chaque successeur est traité avant ses prédécesseurs.
        List<Task> list = new ArrayList<>(tasks.values());
        for (int i = list.size() - 1; i >= 0; i--) {
            Task t = list.get(i);
            int best = -1;
            for (Task succ : t.successors) {
                best = Math.max(best, succ.bottomLevel);
            }
            t.bottomLevel = best + 1;
        }
    }
}

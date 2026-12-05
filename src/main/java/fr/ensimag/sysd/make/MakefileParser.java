package fr.ensimag.sysd.make;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parseur du format Makefile simplifié demandé par le sujet :
 * <ul>
 *   <li>pas de variables ni de caractères spéciaux ($&lt;, $@...) ;</li>
 *   <li>une ligne commençant par une tabulation est une commande de la règle courante ;</li>
 *   <li>une ligne "cibles: dépendances" déclare une règle ;</li>
 *   <li>lignes vides et commentaires (#) ignorés, '\' en fin de ligne = continuation.</li>
 * </ul>
 * Comme GNU make, "a b: c" déclare deux règles indépendantes de même recette.
 */
public final class MakefileParser {

    public static final class ParseException extends RuntimeException {
        public ParseException(String msg) {
            super(msg);
        }
    }

    /** Résultat du parsing : règles indexées par cible (ordre du fichier conservé) + but par défaut. */
    public record Makefile(Map<String, Rule> rules, String defaultGoal) {
    }

    private MakefileParser() {
    }

    public static Makefile parse(Path file) throws IOException {
        return parse(Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    public static Makefile parse(List<String> rawLines) {
        Map<String, Rule> rules = new LinkedHashMap<>();
        String defaultGoal = null;

        List<String> currentTargets = null;
        List<String> currentDeps = null;
        List<String> currentCmds = null;
        int currentLine = 0;

        List<String> lines = joinContinuations(rawLines);
        for (int n = 0; n < lines.size(); n++) {
            String line = lines.get(n);
            int lineNo = n + 1;

            if (line.startsWith("\t")) {
                // Ligne de commande : appartient à la dernière règle déclarée.
                String cmd = line.substring(1).trim();
                if (currentTargets == null) {
                    throw new ParseException("ligne " + lineNo + " : commande hors d'une règle");
                }
                if (!cmd.isEmpty()) {
                    currentCmds.add(cmd);
                }
                continue;
            }

            String stripped = stripComment(line).trim();
            if (stripped.isEmpty()) {
                continue;
            }

            int colon = stripped.indexOf(':');
            if (colon < 0) {
                throw new ParseException("ligne " + lineNo + " : ni règle ni commande : '" + stripped + "'");
            }
            if (stripped.contains("=") && stripped.indexOf('=') < colon) {
                throw new ParseException("ligne " + lineNo + " : les variables ne sont pas supportées");
            }

            // Fin de la règle précédente
            flush(rules, currentTargets, currentDeps, currentCmds, currentLine);

            currentTargets = splitWords(stripped.substring(0, colon));
            currentDeps = splitWords(stripped.substring(colon + 1));
            currentCmds = new ArrayList<>();
            currentLine = lineNo;
            if (currentTargets.isEmpty()) {
                throw new ParseException("ligne " + lineNo + " : règle sans cible");
            }
            if (defaultGoal == null && !currentTargets.get(0).startsWith(".")) {
                defaultGoal = currentTargets.get(0);
            }
        }
        flush(rules, currentTargets, currentDeps, currentCmds, currentLine);

        if (defaultGoal == null) {
            throw new ParseException("Makefile vide : aucune cible");
        }
        return new Makefile(rules, defaultGoal);
    }

    private static void flush(Map<String, Rule> rules, List<String> targets, List<String> deps,
                              List<String> cmds, int line) {
        if (targets == null) {
            return;
        }
        for (String t : targets) {
            if (t.startsWith(".")) {
                continue; // .PHONY, .SUFFIXES ... ignorés
            }
            Rule previous = rules.get(t);
            if (previous != null) {
                // GNU make : plusieurs lignes "t: ..." -> dépendances fusionnées, une seule recette
                List<String> mergedDeps = new ArrayList<>(previous.dependencies());
                mergedDeps.addAll(deps);
                List<String> recipe = cmds.isEmpty() ? previous.commands() : cmds;
                rules.put(t, new Rule(t, mergedDeps, recipe, previous.line()));
            } else {
                rules.put(t, new Rule(t, deps, cmds, line));
            }
        }
    }

    private static List<String> joinContinuations(List<String> raw) {
        List<String> out = new ArrayList<>();
        StringBuilder acc = null;
        for (String l : raw) {
            String line = l.endsWith("\r") ? l.substring(0, l.length() - 1) : l;
            if (acc != null) {
                acc.append(' ').append(line.trim());
            } else {
                acc = new StringBuilder(line);
            }
            if (acc.length() > 0 && acc.charAt(acc.length() - 1) == '\\') {
                acc.setLength(acc.length() - 1);
                continue;
            }
            out.add(acc.toString());
            acc = null;
        }
        if (acc != null) {
            out.add(acc.toString());
        }
        return out;
    }

    private static String stripComment(String line) {
        int hash = line.indexOf('#');
        return hash >= 0 ? line.substring(0, hash) : line;
    }

    private static List<String> splitWords(String s) {
        String t = s.trim();
        if (t.isEmpty()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(t.split("\\s+")));
    }
}

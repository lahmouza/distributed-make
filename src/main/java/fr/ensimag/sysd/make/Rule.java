package fr.ensimag.sysd.make;

import java.util.List;

/**
 * Une règle du Makefile simplifié :
 * <pre>
 * cible: dep1 dep2
 * 	commande1
 * 	commande2
 * </pre>
 */
public record Rule(String target, List<String> dependencies, List<String> commands, int line) {
    public Rule {
        dependencies = List.copyOf(dependencies);
        commands = List.copyOf(commands);
    }
}

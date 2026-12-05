package fr.ensimag.sysd.common;

import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;

/** Construit la configuration Pekko d'un noeud : application.conf + hôte/port de la ligne de commande. */
public final class PekkoConfig {
    /** Nom commun de tous les ActorSystem : les adresses sont pekko://sysd@ip:port/user */
    public static final String SYSTEM_NAME = "sysd";

    private PekkoConfig() {
    }

    public static Config forNode(String host, int port) {
        return ConfigFactory.parseString(
                        "pekko.remote.artery.canonical.hostname = \"" + host + "\"\n"
                                + "pekko.remote.artery.canonical.port = " + port + "\n"
                                // écoute sur toutes les interfaces, mais s'annonce avec l'IP choisie
                                // (celle du réseau rapide sur G5K)
                                + "pekko.remote.artery.bind.hostname = \"0.0.0.0\"\n")
                .withFallback(ConfigFactory.load());
    }

    /** "host:port" -> adresse de l'acteur gardien (racine /user) du système distant. */
    public static String guardianPath(String hostPort) {
        return "pekko://" + SYSTEM_NAME + "@" + hostPort + "/user";
    }
}

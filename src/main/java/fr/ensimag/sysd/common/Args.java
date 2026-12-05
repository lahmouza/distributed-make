package fr.ensimag.sysd.common;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Mini parseur d'arguments "--cle valeur", "--drapeau" et arguments positionnels. */
public final class Args {
    private final Map<String, String> options = new HashMap<>();
    private final List<String> positional = new ArrayList<>();

    public Args(String[] argv, int from) {
        for (int i = from; i < argv.length; i++) {
            String a = argv[i];
            if (a.startsWith("--")) {
                String key = a.substring(2);
                int eq = key.indexOf('=');
                if (eq >= 0) {
                    options.put(key.substring(0, eq), key.substring(eq + 1));
                } else if (i + 1 < argv.length && !argv[i + 1].startsWith("--")) {
                    options.put(key, argv[++i]);
                } else {
                    options.put(key, "true");
                }
            } else if (a.equals("-f") && i + 1 < argv.length) {
                options.put("file", argv[++i]);
            } else {
                positional.add(a);
            }
        }
    }

    public String get(String key, String def) {
        return options.getOrDefault(key, def);
    }

    public String require(String key) {
        String v = options.get(key);
        if (v == null) {
            throw new IllegalArgumentException("option obligatoire manquante : --" + key);
        }
        return v;
    }

    public int getInt(String key, int def) {
        return options.containsKey(key) ? Integer.parseInt(options.get(key)) : def;
    }

    public boolean flag(String key) {
        return Boolean.parseBoolean(options.getOrDefault(key, "false"));
    }

    public List<String> positional() {
        return positional;
    }

    /** "1,10,100" ou "1:1048576:x2" (progression géométrique) -> liste de tailles. */
    public static List<Long> parseSizes(String spec) {
        List<Long> sizes = new ArrayList<>();
        for (String part : spec.split(",")) {
            String[] p = part.split(":");
            if (p.length == 3 && p[2].startsWith("x")) {
                long from = Long.parseLong(p[0]);
                long to = Long.parseLong(p[1]);
                double factor = Double.parseDouble(p[2].substring(1));
                for (double s = from; s <= to; s *= factor) {
                    long v = Math.round(s);
                    if (sizes.isEmpty() || sizes.get(sizes.size() - 1) != v) {
                        sizes.add(v);
                    }
                }
            } else {
                sizes.add(Long.parseLong(part));
            }
        }
        return sizes;
    }
}

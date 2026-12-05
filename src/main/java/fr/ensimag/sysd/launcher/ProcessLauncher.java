package fr.ensimag.sysd.launcher;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Lanceur de processus séquentiel : exécute les lignes d'une recette une par une,
 * chacune dans son propre shell ("sh -c ligne"), comme GNU make, et s'arrête à la
 * première commande en échec.
 */
public final class ProcessLauncher {

    /** Résultat d'une recette : code de retour de la dernière commande exécutée, durée, fin de la sortie. */
    public record Result(int exitCode, long durationNs, String outputTail) {
        public boolean ok() {
            return exitCode == 0;
        }
    }

    private final String shell;
    private final Path workDir;
    private final String extraPath;

    /**
     * @param workDir   répertoire courant des commandes
     * @param extraPath répertoire ajouté au PATH (exécutables des exemples : premier, sum, fuse...)
     */
    public ProcessLauncher(Path workDir, Path extraPath) {
        this.shell = System.getProperty("sysd.shell", "sh");
        this.workDir = workDir;
        this.extraPath = extraPath == null ? null : extraPath.toAbsolutePath().toString();
    }

    /**
     * @param log fichier recevant stdout+stderr (null = sortie héritée du processus Java)
     */
    public Result run(List<String> commands, Path log) throws IOException, InterruptedException {
        long t0 = System.nanoTime();
        int exit = 0;
        for (String cmd : commands) {
            ProcessBuilder pb = new ProcessBuilder(shell, "-c", cmd).directory(workDir.toFile());
            if (extraPath != null) {
                Map<String, String> env = pb.environment();
                String path = env.getOrDefault("PATH", "");
                env.put("PATH", path + File.pathSeparator + extraPath);
            }
            if (log != null) {
                pb.redirectErrorStream(true);
                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
            } else {
                pb.inheritIO();
            }
            exit = pb.start().waitFor();
            if (exit != 0) {
                break;
            }
        }
        long dt = System.nanoTime() - t0;
        return new Result(exit, dt, exit == 0 || log == null ? "" : tail(log, 2000));
    }

    private static String tail(Path f, int max) {
        try {
            byte[] b = Files.readAllBytes(f);
            int from = Math.max(0, b.length - max);
            return new String(b, from, b.length - from, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }
}

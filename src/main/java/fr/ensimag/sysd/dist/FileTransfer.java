package fr.ensimag.sysd.dist;

import fr.ensimag.sysd.dist.Protocol.FileChunk;
import org.apache.pekko.actor.typed.ActorRef;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;

/**
 * Transfert de fichiers par messages Pekko (pas de NFS pour les données).
 * Le fichier est découpé en morceaux pour respecter la taille de trame d'Artery
 * (maximum-frame-size, voir application.conf).
 */
public final class FileTransfer {

    public static final int DEFAULT_CHUNK = 1 << 20; // 1 MiB

    private FileTransfer() {
    }

    /** Envoie le fichier {@code file} sous le nom {@code name}. @return nombre d'octets envoyés */
    public static long send(Path file, String name, ActorRef<? super FileChunk> to, int chunkSize) throws IOException {
        long size = Files.size(file);
        if (size == 0) {
            to.tell(new FileChunk(name, 0, new byte[0], true));
            return 0;
        }
        long offset = 0;
        try (InputStream in = Files.newInputStream(file)) {
            while (offset < size) {
                int len = (int) Math.min(chunkSize, size - offset);
                byte[] buf = in.readNBytes(len);
                if (buf.length != len) {
                    throw new IOException("fichier tronqué pendant la lecture : " + file);
                }
                boolean last = offset + len >= size;
                to.tell(new FileChunk(name, offset, buf, last));
                offset += len;
            }
        }
        return size;
    }

    /** Côté réception : réassemble les morceaux dans {@code dir}. Les fichiers sont écrits au fil de l'eau. */
    public static final class Receiver {
        private final Path dir;
        private final Map<String, OutputStream> open = new HashMap<>();

        public Receiver(Path dir) {
            this.dir = dir;
        }

        /** @return true si ce morceau termine le fichier */
        public boolean accept(FileChunk c) throws IOException {
            OutputStream out = open.get(c.name());
            if (out == null) {
                if (c.offset() != 0) {
                    throw new IOException("morceau hors séquence pour " + c.name() + " (offset " + c.offset() + ")");
                }
                Path p = dir.resolve(c.name());
                if (Files.isSymbolicLink(p)) {
                    Files.delete(p); // ne jamais écrire à travers un lien (vers NFS par ex.)
                }
                Path parent = p.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                out = Files.newOutputStream(p, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                        StandardOpenOption.WRITE);
                open.put(c.name(), out);
            }
            out.write(c.data());
            if (c.last()) {
                out.close();
                open.remove(c.name());
                return true;
            }
            return false;
        }

        public void closeAll() {
            for (OutputStream o : open.values()) {
                try {
                    o.close();
                } catch (IOException ignored) {
                    // arrêt
                }
            }
            open.clear();
        }
    }
}

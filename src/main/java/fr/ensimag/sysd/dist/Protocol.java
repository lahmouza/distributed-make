package fr.ensimag.sysd.dist;

import fr.ensimag.sysd.common.CborSerializable;
import org.apache.pekko.actor.typed.ActorRef;

import java.util.List;

/**
 * Messages échangés entre le maître (MakeMaster) et les workers (MakeWorker).
 *
 * <pre>
 *  Worker                                   Master
 *    | ---- RegisterWorker(self, host, slots) -->|   (répété toutes les secondes
 *    | <------------- Registered(master) --------|    tant que pas d'accusé)
 *    |                                           |
 *    | <---- FileChunk* (entrées manquantes) ----|   ordre FIFO garanti entre
 *    | <---- ExecuteTask(cible, commandes) ------|   deux acteurs : les fichiers
 *    |   ... exécution "sh -c" ...               |   arrivent AVANT la tâche
 *    | ---- FileChunk* (fichier cible) --------->|
 *    | ---- TaskDone / TaskFailed -------------->|
 *    |                    ...                    |
 *    | <------------- Shutdown ------------------|   terminaison détectée par le maître
 * </pre>
 */
public final class Protocol {
    private Protocol() {
    }

    /** Messages reçus par le maître. */
    public interface MasterCommand extends CborSerializable {
    }

    /** Messages reçus par un worker. */
    public interface WorkerCommand extends CborSerializable {
    }

    /**
     * Morceau de fichier. Un fichier de taille S est envoyé en ceil(S / chunk) messages
     * (au moins un, éventuellement vide), le dernier ayant last = true.
     */
    public record FileChunk(String name, long offset, byte[] data, boolean last)
            implements MasterCommand, WorkerCommand {
    }

    // ----- worker -> maître -----

    public record RegisterWorker(ActorRef<WorkerCommand> worker, String host, int slots) implements MasterCommand {
    }

    public record TaskDone(String target, String host, long execNs, boolean producedTarget, long targetSize)
            implements MasterCommand {
    }

    public record TaskFailed(String target, String host, int exitCode, String output) implements MasterCommand {
    }

    // ----- maître -> worker -----

    public record Registered(ActorRef<MasterCommand> master) implements WorkerCommand {
    }

    public record ExecuteTask(String target, List<String> commands, ActorRef<MasterCommand> replyTo)
            implements WorkerCommand {
    }

    public record Shutdown(String reason) implements WorkerCommand {
    }
}

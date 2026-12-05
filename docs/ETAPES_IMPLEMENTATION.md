# Make distribué en Java / Apache Pekko — étapes d'implémentation jusqu'à la séance 3

Ce document explique, étape par étape, ce qui a été implémenté pour suivre le
[planning du projet](https://systemes.pages.ensimag.fr/www-sysd-isi3a/projet/planning/),
jusqu'à l'**évaluation partielle de la séance 3 (3 points)** :

| Séance 3 | Critère | Où dans le dépôt |
|---|---|---|
| 1 pt | Démo du make distribué sur G5K | `scripts/g5k/run_make.sh` (§4) |
| 2 pts | Tableau résumé + courbes de performances brutes, **générés par des scripts** inclus dans le GitLab, avec leurs paramètres | `scripts/g5k/run_all_raw.sh` → `results/<date>_raw/summary.md` + `fig_*.png` + `metadata.txt` (§5) |

---

## 0. Choix technologiques et architecture

### Pourquoi ces choix dans Pekko

Apache Pekko est le fork Apache (licence Apache 2) d'Akka 2.6 : un **modèle d'acteurs**.
Un acteur est un objet qui traite **un message à la fois** et ne partage pas d'état. On
n'a donc ni verrou ni condition à gérer. Pour communiquer entre machines, on envoie des messages
asynchrones (`tell`) à une `ActorRef`, qui peut être locale ou distante. C'est la
*transparence de localisation*.

| Choix | Raison |
|---|---|
| **Acteurs typés** (`pekko-actor-typed`, API Java) | Le protocole est vérifié à la compilation : un worker ne peut recevoir que des `WorkerCommand`. |
| **`provider = remote`** (Artery) et non `cluster` | Le sujet impose un maître central. Le cluster ajouterait un protocole d'appartenance (gossip) inutile, des délais de formation et du bruit dans les mesures. |
| **Transport Artery TCP** | C'est le transport par défaut. Il s'annonce avec l'IP du **réseau rapide** (Omni-Path/InfiniBand en IPoIB). |
| **Sérialisation Jackson CBOR** | C'est un format binaire : les `byte[]` des fichiers passent tels quels, sans base64. Tous les messages réseau implémentent l'interface marqueur `CborSerializable`. |
| **Un seul « fat jar »** (maven-shade) | Un seul fichier à déployer depuis le home NFS. Attention : les `reference.conf` de Pekko doivent être concaténés (`AppendingTransformer`). |
| **Données transférées par messages, pas par NFS** | Le sujet signale que NFS est à éviter : ses performances sont mauvaises et sa cohérence entre nœuds pose problème. Les workers travaillent dans `/tmp`, sur leur disque local. |

### Vue d'ensemble

```
                       ┌─────────────────────────── noeud 0 ───┐
   Makefile ──parse──► │ MakeMaster (acteur)                    │
                       │  - graphe de tâches + file "prêtes"    │
                       │  - dépôt de fichiers (sources+produits)│
                       └───▲───────────────┬────────────────────┘
          RegisterWorker,  │               │ FileChunk*, ExecuteTask,
          FileChunk*,      │               │ Shutdown
          TaskDone/Failed  │               ▼
            ┌──────────────┴───┐   ┌──────────────────┐
            │ MakeWorker n°1   │   │ MakeWorker n°k   │  1 JVM par noeud,
            │ slots = #coeurs  │...│ slots = #coeurs  │  commandes "sh -c"
            │ /tmp/sysd-work   │   │ /tmp/sysd-work   │  dans /tmp
            └──────────────────┘   └──────────────────┘
```

### Arborescence

```
pom.xml                                   build Maven (Pekko 1.1.3, Java 17, fat jar)
src/main/resources/application.conf       config Pekko (Artery, CBOR, tailles de trame, dispatcher bloquant)
src/main/java/fr/ensimag/sysd/
  Main.java                               point d'entrée : seq-make | master | worker | ping | pong | launch-*
  common/   Args, PekkoConfig, CborSerializable
  make/     Rule, MakefileParser, TaskGraph, SequentialMake       (étape 1)
  launcher/ ProcessLauncher, RemoteLauncherBench                  (étape 4)
  bench/    PingPong                                              (étapes 2 et 3)
  dist/     Protocol, FileTransfer, MakeMaster, MakeWorker        (make distribué)
scripts/build.sh                          compilation (télécharge Maven si absent)
scripts/g5k/*.sh                          réservation, mesures, démo, sur Grid'5000
scripts/local/demo_local.sh               démo maître + 2 workers sur une seule machine
analysis/analyse_raw.py                   tableau résumé + courbes + calibration du modèle
makefiles/                                exemples du cours (premier, matrix, blender) + simple + sleep
CAHIER_DE_LABORATOIRE.org                 journal des expériences (exigé par le sujet)
```

---

## 1. Avant la séance 2 — étape 1 : le make séquentiel

Objectif du planning : **parseur, génération du graphe de tâches, ordonnancement local**.

### 1.1 Parseur — `make/MakefileParser.java`

Le format est simplifié : pas de variables ni de `$<`. Le parseur lit le fichier ligne par ligne :

1. Il recolle d'abord les lignes terminées par `\` (continuation).
2. Une ligne qui **commence par une tabulation** est une **commande** de la dernière règle.
   Si aucune règle n'a encore été déclarée, c'est une erreur.
3. Sinon, il retire le commentaire `#…`. Une ligne vide est ignorée.
4. Sinon, la ligne doit contenir `:`. On lit `cibles: dépendances`. Plusieurs cibles
   (`a b: c`) donnent plusieurs règles qui partagent la même recette, comme dans GNU make.
   Si une cible est redéclarée, ses dépendances sont fusionnées.
5. Le **but par défaut** est la première cible qui ne commence pas par `.`.

Le résultat est une `Map<String, Rule>` qui garde l'ordre du fichier, plus le but par défaut.
`Rule` est un `record(target, dependencies, commands, line)`.

Ce parseur a été testé sur les Makefiles du cours :

```
premier/Makefile        21 règles,   21 tâches, profondeur 1
matrix/Makefile       1304 règles, 1302 tâches, profondeur 4
blender_2.59/Makefile  343 règles,  341 tâches, profondeur 2
```

### 1.2 Graphe de tâches — `make/TaskGraph.java`

* On fait un **parcours en profondeur depuis le but**. Seules les règles atteignables deviennent
  des tâches (`Task`).
* Une dépendance **avec règle** crée un arc prédécesseur → successeur.
* Une dépendance **sans règle** est un **fichier source**. Il doit exister, sinon on obtient
  l'erreur « pas de règle pour fabriquer… », comme avec make.
* Les **cycles** sont détectés grâce à un état « en cours de visite » sur la pile de parcours.
* Le parcours produit naturellement un **ordre topologique** (post-ordre).
* La **priorité *bottom-level*** de chaque tâche est la longueur du plus long chemin entre la
  tâche et le but. Elle sert à l'ordonnancement par liste (voir §3). On la calcule en
  parcourant le post-ordre à l'envers.
* Comme `make -B`, on reconstruit toutes les tâches et on ignore les dates de modification.
  Le but est de mesurer des exécutions reproductibles.

### 1.3 Ordonnancement local — `make/SequentialMake.java`

On exécute les tâches dans l'ordre topologique, une à la fois. Pour chacune, on lance ses
commandes avec `ProcessLauncher` dans le répertoire du Makefile, avec ce répertoire ajouté au
`PATH` (comme le conseille le README du cours : `PATH=${PATH}:./`). Le programme s'arrête à la
première erreur. À la fin, il affiche une ligne qu'un script peut lire :
`RESULT seq-make tasks=… makespan_s=…`.
Ce temps T₁ sert de référence pour calculer l'accélération.

```
java -jar target/sysd-make.jar seq-make -f makefiles/simple/Makefile
```

---

## 2. Avant la séance 2 — étapes 2 et 3 : les ping-pongs

### 2.1 Ping-pong de taille variable — `bench/PingPong.java`

Le protocole est celui du planning :

```
A (ping) : t1 ; envoie N octets à B
B (pong) : après réception COMPLÈTE des N octets, renvoie 1 octet à A
A        : t2 à la réception ; on enregistre T(N) = t2 - t1
```

Les messages sont :

* `Data(id, index, count, payload, toFile, replyTo)` : un **morceau** du message de N octets.
* `Ack(id, payload = 1 octet)` : la réponse de taille 1.
* `Stop` : arrête le pong à la fin des mesures.

Voici les points importants pour que la mesure soit juste.

* **Découpage en morceaux (*chunks*) de 1 Mio.** Artery limite la taille d'une trame
  (`maximum-frame-size`). On découpe donc exactement comme le make distribué découpe ses
  fichiers (`FileTransfer`). **Ainsi, la mesure calibre directement le modèle du make.**
* Le pong ne répond qu'à la réception du **dernier** morceau. Comme Pekko garantit
  l'ordre FIFO entre deux acteurs, tous les morceaux précédents ont alors été reçus.
* `replyTo` n'est envoyé que dans le dernier morceau, pour ne pas alourdir les autres.
* Les tampons sont préalloués **hors chronométrage**. Les tailles sont parcourues en progression
  géométrique (`--sizes 1:67108864:x2` donne 1 o, 2 o, …, 64 Mio).
* Il y a des **itérations d'échauffement** (`--warmup`, 5 par défaut) pour laisser le JIT
  compiler et la connexion TCP s'établir. Viennent ensuite `--reps` mesures (30 par défaut :
  30 mesures par point suffisent pour un intervalle de confiance).
* Le ping envoie une **sonde** toutes les 500 ms jusqu'à la première réponse du pong. On peut
  donc démarrer les deux processus dans n'importe quel ordre.
* Le résultat est écrit dans un CSV avec une ligne par mesure : `mode,src,dst,size,chunk,rep,rtt_ns`.
  On garde **toutes** les mesures brutes, pas seulement la moyenne.

On utilise un **modèle affine** : `T(N) = RTT + N / B`.
* `RTT = T(1)`, soit environ 2 × latence.
* Le débit apparent vaut `N / (T(N) − RTT)`.
* `analyse_raw.py` ajuste aussi `a + b·N` par moindres carrés, ce qui donne `B = 1/b`.

### 2.2 Ping-pong avec E/S fichiers (`--file`)

C'est le même échange, mais A **lit** le fichier de N octets sur disque morceau par morceau
pendant l'envoi, et B **écrit** les morceaux dans un fichier avant de répondre. Ce chemin
(disque → réseau → disque) est exactement celui d'une entrée ou d'une sortie de tâche dans
le make distribué. Le fichier source est créé avant les mesures, hors chronométrage.

Le fichier relu est probablement dans le *page cache* : on mesure donc le coût du système
de fichiers, pas celui du disque physique. Il faut l'indiquer dans le rapport.

---

## 3. Avant la séance 2 — étape 4 : le lanceur de processus

### 3.1 `launcher/ProcessLauncher.java`

Ce lanceur séquentiel est partagé par le make séquentiel, le worker et les benchmarks.
Chaque ligne de la recette est lancée dans son propre shell (`sh -c "ligne"`), comme le fait
make. Les lignes s'exécutent l'une après l'autre et on s'arrête au premier code de retour non nul.

* stdout et stderr sont redirigés vers un fichier de log. Un tube non lu pourrait bloquer le
  processus fils.
* En cas d'échec, la fin du log remonte au maître.
* Le résultat contient le code de retour, la durée (fork + exec + wait) et la fin de la sortie.

### 3.2 Performance brute du lanceur — `launcher/RemoteLauncherBench.java`

* **local** (`launch-local`) : on lance `reps` fois `sh -c true` et on mesure le coût de création
  d'un processus.
* **distant** (`launch-remote`) : un « maître minimal » fait exécuter la commande par un vrai
  `MakeWorker` situé sur un autre nœud, une commande à la fois. On enregistre `total_ns`
  (temps vu du maître) et `exec_ns` (temps sur le worker). La différence
  `total − exec` est le **surcoût de l'intergiciel par tâche**. Ce paramètre servira au
  modèle de la séance 4.

---

## 4. Avant la séance 3 — le make distribué

### 4.1 Protocole — `dist/Protocol.java`

```
 Worker                                     Master
   | ---- RegisterWorker(self, host, slots) -->|  répété toutes les 1 s jusqu'à l'accusé
   | <------------ Registered(master) ---------|
   | <---- FileChunk* (entrées manquantes) ----|  FIFO entre 2 acteurs : les fichiers
   | <---- ExecuteTask(cible, commandes) ------|  arrivent AVANT l'ordre d'exécution
   |       ... sh -c dans /tmp ...             |
   | ---- FileChunk* (fichier cible) --------->|  recueil des résultats
   | ---- TaskDone / TaskFailed -------------->|
   | <---------------- Shutdown ---------------|  terminaison
```

### 4.2 Le maître — `dist/MakeMaster.java`

1. **Démarrage.** Le maître parse le Makefile, construit le graphe puis attend `--workers K`
   inscriptions. Il surveille chaque worker avec `watchWith`. Quand les K workers sont inscrits,
   il démarre le chronomètre et place dans la file « prêtes » les tâches sans prédécesseur.
2. **Ordonnancement par liste, dynamique et centralisé** (exigé par le sujet). La file
   « prêtes » est une `PriorityQueue` triée par *bottom-level* décroissant, puis par ordre
   d'arrivée. Tant qu'il existe une tâche prête **et** un slot libre (un slot par cœur et par
   worker), on l'affecte. C'est dynamique : chaque `TaskDone` libère un slot et peut rendre
   des successeurs prêts, et la boucle d'affectation recommence aussitôt.
3. **Choix du worker (localité).** Parmi les workers qui ont un slot libre, on choisit
   celui qui possède **déjà le plus d'octets d'entrées** de la tâche. En cas d'égalité, on prend
   le plus libre. On réduit ainsi les transferts : c'est l'une des « fonctionnalités
   supplémentaires » proposées par le sujet.
4. **Gestion des fichiers (pas de NFS).** Le maître est le **dépôt de référence**. Les sources
   sont lues dans le répertoire du Makefile, et les fichiers produits sont écrits dans
   `--outdir` (sur le `/tmp` local). Pour chaque worker, le maître mémorise les fichiers que
   celui-ci possède déjà. Avant `ExecuteTask`, il n'envoie que les entrées manquantes, en
   morceaux de 1 Mio.
5. **Synchronisation.** Pekko garantit l'ordre FIFO des messages entre une paire d'acteurs
   donnée. Les `FileChunk` d'une entrée arrivent donc avant l'`ExecuteTask` correspondant. De
   même, les morceaux de la cible renvoyée arrivent avant `TaskDone`. Aucun accusé
   intermédiaire n'est nécessaire.
6. **Règles sans commande** (`all: c`). Elles sont « exécutées » sur le maître sans aucun envoi.
7. **Détection de la terminaison.** Le maître connaît le nombre total de tâches. Quand
   `done == total`, il affiche `RESULT dist-make tasks=… workers=… slots=… makespan_s=…
   bytes_sent=… bytes_received=…`, envoie `Shutdown` à chaque worker et arrête son
   `ActorSystem`. `Main` termine alors la JVM avec le bon code de sortie.
8. **Pannes.** Le sujet autorise à demander à l'utilisateur de relancer. Si une commande
   échoue (`TaskFailed`, avec la fin de sa sortie) ou si un worker disparaît (`Terminated`),
   tout s'arrête avec un code de sortie non nul.
9. **Traces.** Le fichier `tasks.csv` contient, pour chaque tâche, la cible, l'hôte, la date
   d'envoi, la date de fin, le temps d'exécution et les octets entrants et sortants. On pourra
   en tirer des diagrammes de Gantt et des analyses pour la séance 4.

### 4.3 Le worker — `dist/MakeWorker.java`

* On lance une JVM par nœud, avec `slots` égal au nombre de cœurs (`availableProcessors` par
  défaut).
* Le répertoire de travail est local (`/tmp/sysd-work-$USER`). Les exécutables des exemples
  (`premier`, `split`, `multiply`…) sont rendus accessibles par le `PATH` (`--tools`) et par des
  liens symboliques dans le répertoire de travail, car `matrix` appelle `./split`. Les données,
  elles, sont toujours transférées.
* Les commandes bloquent (`waitFor`). Elles s'exécutent donc sur un **dispatcher dédié**
  (`sysd.blocking-dispatcher`, 128 threads), via `CompletableFuture` + `pipeToSelf`, et ne
  bloquent jamais les threads des acteurs.
* À la fin d'une commande réussie, le worker renvoie la cible au maître si le fichier existe,
  puis envoie `TaskDone`. Il garde aussi la cible en local : si un successeur lui est confié,
  aucun transfert n'est nécessaire.
* Le worker renvoie son inscription toutes les secondes jusqu'à `Registered`. On peut donc
  démarrer maître et workers dans n'importe quel ordre. Le worker surveille ensuite le maître
  et s'arrête s'il disparaît.

### 4.4 Démonstration

Sur une seule machine :

```
scripts/build.sh
scripts/local/demo_local.sh makefiles/simple/Makefile
```

Sur Grid'5000 (démo séance 3), depuis le frontend :

```bash
cd ~/sysDistribue && scripts/build.sh
scripts/g5k/reserve.sh 3 1:00:00 dahu          # oarsub -I : on arrive sur le 1er noeud
# exemple premier : compiler l'exécutable une fois
(cd makefiles/premier && gcc -O2 -o premier premier.c -lm)
scripts/g5k/run_make.sh makefiles/premier/Makefile
# instance paramétrable : 192 tâches de 2 s
sh makefiles/sleep/generate.sh 192 2 > makefiles/sleep/Makefile
REPS=3 scripts/g5k/run_make.sh makefiles/sleep/Makefile
# référence séquentielle
scripts/g5k/run_seq_make.sh makefiles/premier/Makefile
```

`run_make.sh` démarre le maître sur le 1er nœud et un worker sur chaque nœud (par `oarsh`),
avec les IP du **réseau rapide** (`myip.sh`, interface `ib*` par défaut, réglable avec
`NET_IFACE`). Il range `master.log`, `worker-*.log` et `tasks.csv` dans `results/<date>_make_<nom>/runN/`
et ajoute une ligne à `makespan.csv`.

---

## 5. Avant la séance 3 — mesures des performances brutes (2 points)

Une seule commande, à lancer dans une réservation d'au moins **2 nœuds** :

```bash
scripts/g5k/run_all_raw.sh
```

Elle enchaîne les mesures suivantes, en écrivant tout dans le **même** dossier `results/<date>_raw/` :

| Script | Mesure | Fichier |
|---|---|---|
| `bench_pingpong.sh mem` | latence et débit de Pekko/Artery entre 2 nœuds, de 1 o à 64 Mio | `pingpong.csv` |
| `bench_pingpong.sh file` | idem avec lecture et écriture de fichiers | `pingpong.csv` (mode=file) |
| `bench_launcher.sh` | coût de lancement d'un processus, local et distant | `launcher.csv` |
| `bench_nfs.sh` | latence et débit de NFS (écriture sur A, lecture sur B), pour comparer | `nfs.csv` |
| `analyse_raw.py` | **tableau résumé** (médiane, moyenne ± IC95, min, max, débit) et **courbes** | `summary.md`, `summary_pingpong.csv`, `fig_*.png` |

Chaque script **ajoute ses paramètres** à `metadata.txt` : SHA git, date, ID du job OAR, nœuds,
CPU, interface réseau, version de Java, options de la JVM, tailles et nombre de répétitions.
`summary.md` recopie ces métadonnées. Le tableau et les courbes sont donc toujours
accompagnés des paramètres qui les ont produits, comme l'exige le critère de la séance 3.

Sur les courbes, **tous les points** apparaissent (transparents), avec la médiane et le modèle
affine ajusté. C'est l'une des présentations statistiquement fondées que recommande le cours.

**Avant la séance 3, à faire sur G5K :**

```bash
scripts/g5k/run_all_raw.sh
git add results/<date>_raw && git commit -m "mesures brutes dahu" && git push
```

---


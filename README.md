# distributed-make

**Un GNU make distribué, écrit en Java avec Apache Pekko, qui exécute un Makefile sur plusieurs machines d'un cluster.**

![Java](https://img.shields.io/badge/Java-17+-ED8B00?logo=openjdk&logoColor=white)
![Apache Pekko](https://img.shields.io/badge/Apache%20Pekko-1.1.3-1F6FEB)
![Maven](https://img.shields.io/badge/Maven-build-C71A36?logo=apachemaven&logoColor=white)
![Grid'5000](https://img.shields.io/badge/testé%20sur-Grid'5000-2E7D32)

> Sur 3 nœuds Grid'5000 (64 cœurs), le Makefile `premier` passe de **173 s** en séquentiel à **13,5 s** en distribué, soit une **accélération de 12,8×**.

---

## Sommaire

- [Fonctionnalités](#fonctionnalités)
- [Architecture](#architecture)
- [Résultats](#résultats)
- [Démarrage rapide](#démarrage-rapide)
- [Sur Grid'5000](#sur-grid5000)
- [Organisation du code](#organisation-du-code)
- [Documentation](#documentation)

## Fonctionnalités

| | |
|---|---|
| **Parseur de Makefile** | Il gère les règles, les commandes, les cibles multiples et les lignes continuées par `\`. Il détecte les cycles et signale les fichiers sources manquants. |
| **Graphe de tâches** | Le graphe est construit par un parcours en profondeur depuis le but, ce qui donne un ordre topologique. Les graphes testés vont jusqu'à **1 302 tâches**. |
| **Ordonnancement par liste** | Les tâches les plus prioritaires passent d'abord : la priorité est la longueur du plus long chemin restant jusqu'au but (*bottom-level*). À priorité égale, une tâche va de préférence sur le worker qui a déjà ses fichiers. |
| **Maître / workers** | Les acteurs typés Pekko communiquent par Artery TCP. Le protocole est vérifié à la compilation et le code n'a aucun verrou. |
| **Transfert de fichiers** | Les fichiers circulent par messages Pekko, en morceaux de 1 Mio sérialisés en CBOR. Les workers travaillent dans `/tmp` et n'ont pas besoin de NFS. |
| **Benchmarks intégrés** | Ping-pong (latence et débit), surcoût du lancement de tâches à distance, comparaison avec NFS. Un script Python produit les tableaux et les courbes. |

## Architecture

```mermaid
flowchart LR
    MF[/Makefile/] -->|parse| M

    subgraph N0["Nœud maître"]
        M["MakeMaster<br/>graphe de tâches · file des tâches prêtes<br/>dépôt de fichiers"]
    end

    subgraph N1["Nœud 1"]
        W1["MakeWorker<br/>k slots · /tmp"]
    end
    subgraph Nk["Nœud k"]
        Wk["MakeWorker<br/>k slots · /tmp"]
    end

    M -- "ExecuteTask, FileChunk" --> W1
    M -- "ExecuteTask, FileChunk" --> Wk
    W1 -- "TaskDone, FileChunk" --> M
    Wk -- "TaskDone, FileChunk" --> M
```

1. Le **maître** lit le Makefile, construit le graphe et attend que les workers s'enregistrent.
2. Dès qu'une tâche est **prête**, c'est-à-dire que toutes ses dépendances sont faites, elle va à un worker qui a un slot libre. Le maître lui envoie d'abord les fichiers qui lui manquent.
3. Le **worker** lance les commandes avec `sh -c`, renvoie les fichiers produits, puis signale `TaskDone`. Cela libère les tâches qui en dépendaient.

## Résultats

Mesures sur Grid'5000, site de Grenoble, cluster **dahu** : 1 maître et 2 workers de 32 slots chacun, réseau Omni-Path. Chaque mesure a été répétée 3 fois.

| Makefile | Tâches | Séquentiel | Distribué (64 slots) | Accélération |
|---|---:|---:|---:|---:|
| `premier` (recherche de nombres premiers) | 21 | 173,1 s | **13,5 s** | **12,8×** |
| `sleep` (128 × `sleep 2`) | 129 | ≈ 256 s (théorique) | **4,2 s** | ≈ 61× |

Performances brutes de la couche réseau :

| Mesure | Valeur |
|---|---|
| Temps d'aller-retour d'un message Pekko | 0,62 ms |
| Débit maximal (un seul flux) | ≈ 490 Mo/s |
| Surcoût d'une tâche lancée à distance | ≈ 3,8 ms |

Le débit est plafonné par la sérialisation dans Pekko, et non par le réseau. Le cluster de Lille, dont le lien est plus lent, atteint d'ailleurs un débit plus élevé (≈ 600 Mo/s).

<p align="center">
  <img src="results/2026-11-18_085827_raw/fig_pingpong_time.png" width="45%" alt="Temps d'aller-retour en fonction de la taille du message">
  <img src="results/2026-11-18_085827_raw/fig_pingpong_bw.png" width="45%" alt="Débit en fonction de la taille du message">
</p>

Tous les tableaux et toutes les courbes sont produits par des scripts : voir [`results/`](results/) et [`analysis/analyse_raw.py`](analysis/analyse_raw.py).

## Démarrage rapide

**Prérequis** : Java 17 ou plus. Maven est téléchargé automatiquement s'il n'est pas installé.

```bash
# Compilation -> target/sysd-make.jar (un seul jar qui contient tout)
scripts/build.sh

# Démo locale : 1 maître + 2 workers sur 127.0.0.1
scripts/local/demo_local.sh
```

Utilisation manuelle :

```bash
J="java -jar target/sysd-make.jar"

$J seq-make -f makefiles/simple/Makefile                      # make séquentiel (référence)
$J master   -f makefiles/simple/Makefile --workers 2 --host IP # maître
$J worker   --master IP:25520 --host IP_LOCALE --slots 32      # un worker par nœud

# Benchmarks
$J pong --host IPB ; $J ping --peer IPB:25530 --host IPA --out pp.csv [--file]
$J launch-local --out l.csv ; $J launch-remote --out l.csv     # (+ worker --master IPA:25540)
```

Pour les exemples : `premier` se compile avec `gcc -O2 -o premier premier.c -lm` et a besoin de `bc`. Les scripts de `matrix` demandent `perl`.

## Sur Grid'5000

```bash
scripts/g5k/reserve.sh 3 1:00:00 dahu                    # réservation interactive de 3 nœuds
scripts/g5k/run_all_raw.sh                               # performances brutes -> summary.md + fig_*.png
scripts/g5k/run_make.sh     makefiles/premier/Makefile   # make distribué
scripts/g5k/run_seq_make.sh makefiles/premier/Makefile   # référence séquentielle
```

| Variable | Rôle |
|---|---|
| `NET_IFACE` | Interface du réseau rapide (`auto` choisit `ib*`) |
| `NWORKERS`, `SLOTS` | Nombre de workers et de slots par worker |
| `REPS`, `SIZES` | Nombre de répétitions et tailles de messages des benchmarks |
| `JAVA_OPTS` | Options passées à la JVM |

## Organisation du code

```
src/main/java/fr/ensimag/sysd/
├── Main.java          point d'entrée : seq-make | master | worker | ping | pong | launch-*
├── make/              parseur, graphe de tâches, make séquentiel
├── dist/              protocole, maître, worker, transfert de fichiers
├── launcher/          lancement de processus et benchmark du lancement à distance
├── bench/             ping-pong latence / débit
└── common/            arguments, configuration Pekko, sérialisation
scripts/               compilation, démo locale, campagnes Grid'5000
analysis/              tableaux et courbes (Python / pandas)
makefiles/             exemples : premier, matrix, blender, simple, sleep
results/               mesures brutes et figures
```

## Documentation

Les choix techniques et les étapes d'implémentation sont expliqués en détail dans
[docs/ETAPES_IMPLEMENTATION.md](docs/ETAPES_IMPLEMENTATION.md).

---

<sub>Projet de systèmes distribués, Ensimag ISI 3A, 2026.</sub>

# sysd-make — make distribué en Java / Apache Pekko

Projet de Systèmes distribués de l'Ensimag (ISI 3A) : une version distribuée de GNU make,
validée expérimentalement sur Grid'5000.

* Les **étapes d'implémentation, expliquées en détail** jusqu'à la séance 3 sont dans
  [docs/ETAPES_IMPLEMENTATION.md](docs/ETAPES_IMPLEMENTATION.md).
* Le journal des expériences est dans [CAHIER_DE_LABORATOIRE.org](CAHIER_DE_LABORATOIRE.org).

## Compiler

```bash
scripts/build.sh            # produit target/sysd-make.jar (Java 17+, Maven téléchargé si absent)
```

## Utiliser

```bash
J="java -jar target/sysd-make.jar"
$J seq-make -f makefiles/simple/Makefile                       # make séquentiel
$J master -f makefiles/simple/Makefile --workers 2 --host IP    # maître
$J worker --master IP:25520 --host IP_LOCALE --slots 32         # un worker par noeud
$J pong --host IPB ; $J ping --peer IPB:25530 --host IPA --out pp.csv [--file]
$J launch-local --out l.csv ; $J launch-remote --out l.csv (+ worker --master IPA:25540)
```

Démo locale (1 maître + 2 workers sur 127.0.0.1) : `scripts/local/demo_local.sh`

## Sur Grid'5000

```bash
scripts/g5k/reserve.sh 3 1:00:00 dahu       # réservation interactive
scripts/g5k/run_all_raw.sh                  # performances brutes -> results/<date>_raw/summary.md + fig_*.png
scripts/g5k/run_make.sh makefiles/premier/Makefile          # démo make distribué
scripts/g5k/run_seq_make.sh makefiles/premier/Makefile      # référence séquentielle
```

Variables utiles : `NET_IFACE` (interface du réseau rapide, `auto` = `ib*`), `JAVA_OPTS`,
`REPS`, `SIZES`, `NWORKERS`, `SLOTS`.

Prérequis des exemples : `premier` doit être compilé (`gcc -O2 -o premier premier.c -lm`) et `bc`
doit être installé. Les scripts de `matrix` demandent perl.

#!/usr/bin/env bash
# Démo sur UNE machine (sans G5K) : 1 maître + 2 workers sur 127.0.0.1, ports différents.
#   usage : scripts/local/demo_local.sh [Makefile]   (défaut : makefiles/simple/Makefile)
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
JAR=$ROOT/target/sysd-make.jar
MF=$(cd "$(dirname "${1:-$ROOT/makefiles/simple/Makefile}")" && pwd)/$(basename "${1:-Makefile}")
MFDIR=$(dirname "$MF")
TMP=${TMPDIR:-/tmp}/sysd-demo
rm -rf "$TMP" && mkdir -p "$TMP"

java -jar "$JAR" master -f "$MF" --workers 2 --host 127.0.0.1 --port 25520 \
    --outdir "$TMP/out" --results "$TMP/results" > "$TMP/master.log" 2>&1 &
M=$!
for i in 1 2; do
    java -jar "$JAR" worker --master 127.0.0.1:25520 --host 127.0.0.1 --port $((25520 + i)) \
        --slots 2 --workdir "$TMP/w$i" --tools "$MFDIR" > "$TMP/worker$i.log" 2>&1 &
done
wait $M && echo "maître : OK" || echo "maître : ÉCHEC"
wait || true
grep RESULT "$TMP/master.log" || tail -20 "$TMP/master.log"
echo "--- répartition des tâches (tasks.csv)"; cat "$TMP/results/tasks.csv"
echo "--- fichiers produits dans $TMP/out :"; ls -l "$TMP/out"

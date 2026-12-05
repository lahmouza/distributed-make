#!/usr/bin/env bash
# Make séquentiel de référence (T1, pour l'accélération) sur un noeud.
# Le répertoire du Makefile est copié dans /tmp pour ne pas mesurer NFS.
#   usage : run_seq_make.sh chemin/vers/Makefile [cible]     (REPS, OUT)
source "$(dirname "$0")/common.sh"

MF=$(readlink -f "$1")
TARGET=${2:-}
MFDIR=$(dirname "$MF")
REPS=${REPS:-1}
DIR=$(results_dir seqmake_$(basename "$MFDIR"))
write_meta "$DIR" "seq-make" "makefile=$MF target=${TARGET:-defaut} node=$(hostname) reps=$REPS"
CSV=$DIR/seq_makespan.csv
[ -s "$CSV" ] || echo "makefile,rep,tasks,makespan_s" > "$CSV"
for r in $(seq 0 $((REPS - 1))); do
    W=/tmp/sysd-seq-$USER
    rm -rf "$W" && cp -r "$MFDIR" "$W"
    LINE=$($JAVA $JAVA_OPTS -jar "$JAR" seq-make -f "$W/$(basename "$MF")" $TARGET 2>"$DIR/seq-$r.log" | grep '^RESULT')
    T=$(echo "$LINE" | tr ' ' '\n' | grep '^tasks=' | cut -d= -f2)
    S=$(echo "$LINE" | tr ' ' '\n' | grep '^makespan_s=' | cut -d= -f2)
    echo "$(basename "$MFDIR"),$r,$T,$S" >> "$CSV"
    echo "   rep $r : $S s"
done
rm -rf /tmp/sysd-seq-$USER
echo ">> résultats : $CSV"

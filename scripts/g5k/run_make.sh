#!/usr/bin/env bash
# Make distribué sur la réservation courante.
#   usage : run_make.sh chemin/vers/Makefile [cible]
# Variables :
#   NWORKERS  nombre de workers (défaut : tous les noeuds)
#   SLOTS     slots par worker (défaut : nombre de coeurs du noeud)
#   MASTER_ALSO_WORKER=1  le noeud du maître héberge aussi un worker (défaut 1)
#   REPS      nombre d'exécutions (défaut 1), OUT
source "$(dirname "$0")/common.sh"

MF=$(readlink -f "$1")
TARGET=${2:-}
MFDIR=$(dirname "$MF")
REPS=${REPS:-1}
MASTER_ALSO_WORKER=${MASTER_ALSO_WORKER:-1}

mapfile -t N < <(nodes)
M=${N[0]}
if [ "$MASTER_ALSO_WORKER" = 1 ]; then WN=("${N[@]}"); else WN=("${N[@]:1}"); fi
NWORKERS=${NWORKERS:-${#WN[@]}}
WN=("${WN[@]:0:$NWORKERS}")
IPM=$(node_ip "$M")
declare -A IP
for n in "${WN[@]}"; do IP[$n]=$(node_ip "$n"); done

DIR=$(results_dir make_$(basename "$MFDIR"))
write_meta "$DIR" "dist-make" "makefile=$MF target=${TARGET:-defaut} master=$M($IPM) workers=${WN[*]} slots=${SLOTS:-nproc} reps=$REPS"
CSV=$DIR/makespan.csv
[ -s "$CSV" ] || echo "makefile,rep,tasks,workers,slots,makespan_s,bytes_sent,bytes_received" > "$CSV"

for r in $(seq 0 $((REPS - 1))); do
    RUN=$DIR/run$r
    mkdir -p "$RUN"
    echo ">> exécution $r : maître $M ($IPM), ${#WN[@]} worker(s)"
    on "$M" "rm -rf /tmp/sysd-out-$USER && $JAVA $JAVA_OPTS -jar $JAR master -f $MF ${TARGET:+--target $TARGET} \
        --workers ${#WN[@]} --host $IPM --port 25520 --outdir /tmp/sysd-out-$USER --results $RUN" \
        > "$RUN/master.log" 2>&1 &
    MPID=$!
    WPIDS=()
    i=0
    for n in "${WN[@]}"; do
        on "$n" "rm -rf /tmp/sysd-work-$USER && $JAVA $JAVA_OPTS -jar $JAR worker --master $IPM:25520 \
            --host ${IP[$n]} --port 25521 --workdir /tmp/sysd-work-$USER --tools $MFDIR ${SLOTS:+--slots $SLOTS}" \
            > "$RUN/worker-$i-$n.log" 2>&1 &
        WPIDS+=($!)
        i=$((i + 1))
    done
    if wait $MPID; then
        LINE=$(grep '^RESULT dist-make' "$RUN/master.log")
        echo "   $LINE"
        val() { echo "$LINE" | tr ' ' '\n' | grep "^$1=" | cut -d= -f2; }
        echo "$(basename "$MFDIR"),$r,$(val tasks),$(val workers),$(val slots),$(val makespan_s),$(val bytes_sent),$(val bytes_received)" >> "$CSV"
    else
        echo "!! échec, voir $RUN/master.log" >&2
    fi
    for p in "${WPIDS[@]}"; do wait "$p" || true; done
done
echo ">> résultats : $CSV"

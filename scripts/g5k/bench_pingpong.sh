#!/usr/bin/env bash
# Ping-pong de taille variable entre les 2 premiers noeuds de la réservation.
#   usage : bench_pingpong.sh [mem|file]
# Variables : SIZES (1:67108864:x2), REPS (30), WARMUP (5), CHUNK (1048576), OUT
# Avec un seul noeud, le ping-pong se fait en local (boucle locale) : le noter !
source "$(dirname "$0")/common.sh"

MODE=${1:-mem}
SIZES=${SIZES:-1:67108864:x2}
REPS=${REPS:-30}
WARMUP=${WARMUP:-500}   # échauffement GLOBAL (toutes tailles), non enregistré
CHUNK=${CHUNK:-1048576}

mapfile -t N < <(nodes)
A=${N[0]}
B=${N[1]:-${N[0]}}
IPA=$(node_ip "$A")
IPB=$(node_ip "$B")
DIR=$(results_dir pingpong)
write_meta "$DIR" "pingpong-$MODE" "mode=$MODE A=$A($IPA) B=$B($IPB) sizes=$SIZES reps=$REPS warmup=$WARMUP chunk=$CHUNK"

FILEOPTS=""
[ "$MODE" = file ] && FILEOPTS="--file --srcdir /tmp/sysd-ping-$USER"

echo ">> pong sur $B ($IPB), ping sur $A ($IPA), mode $MODE"
on "$B" "$JAVA $JAVA_OPTS -jar $JAR pong --host $IPB --port 25530 --dir /tmp/sysd-pong-$USER" \
    > "$DIR/pong-$MODE.log" 2>&1 &
PONG=$!
on "$A" "$JAVA $JAVA_OPTS -jar $JAR ping --host $IPA --port 25531 --peer $IPB:25530 \
    --sizes $SIZES --reps $REPS --warmup $WARMUP --chunk $CHUNK $FILEOPTS --out $DIR/pingpong.csv" \
    > "$DIR/ping-$MODE.log" 2>&1
wait $PONG || true
on "$A" "rm -rf /tmp/sysd-ping-$USER"; on "$B" "rm -rf /tmp/sysd-pong-$USER"
echo ">> résultats : $DIR/pingpong.csv"

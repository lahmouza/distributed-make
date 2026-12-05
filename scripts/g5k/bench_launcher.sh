#!/usr/bin/env bash
# Performance brute du lanceur de processus :
#   - local  : fork+exec+wait de CMD sur le noeud A ;
#   - remote : A (maître minimal) fait exécuter CMD par un worker sur B, une commande à la fois.
# Variables : CMD (true), REPS (100), WARMUP (10), OUT
source "$(dirname "$0")/common.sh"

CMD=${CMD:-true}
REPS=${REPS:-100}
WARMUP=${WARMUP:-10}

mapfile -t N < <(nodes)
A=${N[0]}
B=${N[1]:-${N[0]}}
IPA=$(node_ip "$A")
IPB=$(node_ip "$B")
DIR=$(results_dir launcher)
write_meta "$DIR" "launcher" "cmd=$CMD A=$A($IPA) B=$B($IPB) reps=$REPS warmup=$WARMUP"

echo ">> lanceur local sur $A"
on "$A" "$JAVA $JAVA_OPTS -jar $JAR launch-local --cmd '$CMD' --warmup $WARMUP --reps $REPS --out $DIR/launcher.csv" \
    > "$DIR/launch-local.log" 2>&1

echo ">> lanceur distant : maître $A -> worker $B"
on "$A" "$JAVA $JAVA_OPTS -jar $JAR launch-remote --host $IPA --port 25540 --cmd '$CMD' --warmup $WARMUP --reps $REPS --out $DIR/launcher.csv" \
    > "$DIR/launch-remote.log" 2>&1 &
M=$!
on "$B" "$JAVA $JAVA_OPTS -jar $JAR worker --master $IPA:25540 --host $IPB --port 25541 --slots 1 --workdir /tmp/sysd-launch-$USER" \
    > "$DIR/launch-worker.log" 2>&1 &
W=$!
wait $M
wait $W || true
echo ">> résultats : $DIR/launcher.csv"

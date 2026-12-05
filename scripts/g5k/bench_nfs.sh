#!/usr/bin/env bash
# Performance brute de NFS (home G5K), pour comparaison avec le transfert par Pekko.
# Notre make n'utilise PAS NFS pour les données ; seuls le jar et les exécutables y sont lus.
#   write : A écrit un fichier de taille S dans le home (dd ... conv=fsync)
#   read  : B relit ce fichier (B n'a pas le fichier en cache : vraie lecture NFS)
# Variables : SIZES (liste en octets), REPS (10), OUT
source "$(dirname "$0")/common.sh"

SIZES=${SIZES:-"1 1024 65536 1048576 16777216 67108864"}
REPS=${REPS:-10}
mapfile -t N < <(nodes)
A=${N[0]}
B=${N[1]:-${N[0]}}
DIR=$(results_dir nfs)
write_meta "$DIR" "nfs" "A=$A B=$B sizes=$SIZES reps=$REPS"
TESTDIR=$HOME/.sysd-nfs-test
mkdir -p "$TESTDIR"
CSV=$DIR/nfs.csv
[ -s "$CSV" ] || echo "op,size,rep,ns" > "$CSV"

for S in $SIZES; do
    for r in $(seq 0 $((REPS - 1))); do
        F=$TESTDIR/f_${S}_$r
        SRC=/tmp/sysd-nfs-src-$USER
        # source générée en local (/tmp), hors chronométrage
        T=$(on "$A" "head -c $S /dev/urandom > $SRC; t0=\$(date +%s%N); dd if=$SRC of=$F bs=1M conv=fsync status=none; t1=\$(date +%s%N); rm -f $SRC; echo \$((t1-t0))")
        echo "write,$S,$r,$T" >> "$CSV"
        T=$(on "$B" "t0=\$(date +%s%N); cat $F > /dev/null; t1=\$(date +%s%N); echo \$((t1-t0))")
        echo "read,$S,$r,$T" >> "$CSV"
        rm -f "$F"
    done
done
rm -rf "$TESTDIR"
echo ">> résultats : $CSV"

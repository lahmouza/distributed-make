#!/usr/bin/env bash
# Campagne complète pour l'évaluation de la séance 3, à soumettre en batch depuis le frontend :
#   oarsub -l nodes=3,walltime=1:30:00 -p dahu ~/sysDistribue/scripts/g5k/seance3.sh
# 1) performances brutes (ping-pong mem/file, lanceur, NFS) + tableau + courbes
# 2) démo du make distribué : maître sur le 1er noeud, 2 workers dahu = 64 coeurs
# 3) références séquentielles
set -uo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
cd "$ROOT"
STAMP=$(date +%Y-%m-%d_%H%M%S)
LOG=$ROOT/results/${STAMP}_seance3.log
exec > >(tee -a "$LOG") 2>&1

echo "=== noeuds et interfaces"
for n in $(uniq "$OAR_NODEFILE"); do
    echo "--- $n : $(oarsh "$n" 'nproc; ip -4 -o addr | awk "{print \$2, \$4}" | tr "\n" " "')"
done

echo "=== 1) performances brutes"
OUT=$ROOT/results/${STAMP}_raw "$HERE/run_all_raw.sh"

echo "=== 2) make distribué (2 workers x 32 coeurs, maître seul sur le 1er noeud)"
export MASTER_ALSO_WORKER=0
export SLOTS=${SLOTS:-32}   # 32 coeurs PHYSIQUES par worker (nproc compte les threads SMT)
"$HERE/run_make.sh" makefiles/simple/Makefile
(cd makefiles/premier && gcc -O2 -o premier premier.c -lm)
command -v bc >/dev/null || echo "!! bc absent : l'exemple premier échouera"
REPS=3 OUT=$ROOT/results/${STAMP}_make_premier "$HERE/run_make.sh" makefiles/premier/Makefile
sh makefiles/sleep/generate.sh 128 2 > makefiles/sleep/Makefile
REPS=3 OUT=$ROOT/results/${STAMP}_make_sleep "$HERE/run_make.sh" makefiles/sleep/Makefile

echo "=== 3) références séquentielles"
REPS=1 OUT=$ROOT/results/${STAMP}_make_premier "$HERE/run_seq_make.sh" makefiles/premier/Makefile
echo "=== fin"

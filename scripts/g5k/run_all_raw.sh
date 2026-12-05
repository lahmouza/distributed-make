#!/usr/bin/env bash
# Livrable séance 3 : toutes les mesures de performances BRUTES, puis tableau résumé et courbes.
# Une seule commande, tous les paramètres sont conservés dans metadata.txt.
#   usage (dans une réservation d'au moins 2 noeuds) : scripts/g5k/run_all_raw.sh
# Variables : SKIP_NFS=1 pour ne pas mesurer NFS ; voir chaque script pour les autres.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
export OUT=${OUT:-$ROOT/results/$(date +%Y-%m-%d_%H%M%S)_raw}
mkdir -p "$OUT"

"$HERE/bench_pingpong.sh" mem
"$HERE/bench_pingpong.sh" file
"$HERE/bench_launcher.sh"
[ "${SKIP_NFS:-0}" = 1 ] || "$HERE/bench_nfs.sh"

python3 "$ROOT/analysis/analyse_raw.py" "$OUT"
echo ">> tableau résumé : $OUT/summary.md ; courbes : $OUT/fig_*.png"

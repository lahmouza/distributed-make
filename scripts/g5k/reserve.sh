#!/usr/bin/env bash
# Réservation interactive sur Grid'5000 (à lancer depuis le frontend du site, ex. fgrenoble).
#   usage : reserve.sh [nb_noeuds] [durée] [cluster]
# Exemple : reserve.sh 3 2:00:00 dahu   -> 3 noeuds dahu (32 coeurs chacun) pendant 2 h
# Pour les mesures sur 64 coeurs du sujet : 2 workers dahu (2 x 32) + le maître.
NODES=${1:-2}
WALLTIME=${2:-1:00:00}
CLUSTER=${3:-dahu}
echo "oarsub -I -l nodes=$NODES,walltime=$WALLTIME -p $CLUSTER"
exec oarsub -I -l "nodes=$NODES,walltime=$WALLTIME" -p "$CLUSTER"

#!/bin/sh
# Instance paramétrable "plate" : N tâches indépendantes de D secondes, puis une racine.
# usage : ./generate.sh N D > Makefile
N=${1:-64}
D=${2:-1}
printf 'all.out:'
i=1; while [ "$i" -le "$N" ]; do printf ' t%d.out' "$i"; i=$((i+1)); done
printf '\n\tcat'
i=1; while [ "$i" -le "$N" ]; do printf ' t%d.out' "$i"; i=$((i+1)); done
printf ' > all.out\n\n'
i=1; while [ "$i" -le "$N" ]; do
  printf 't%d.out:\n\tsleep %s && hostname > t%d.out\n\n' "$i" "$D" "$i"
  i=$((i+1))
done

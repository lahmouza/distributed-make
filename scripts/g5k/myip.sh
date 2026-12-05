#!/bin/sh
# Affiche l'IPv4 du noeud courant sur l'interface demandée.
#   myip.sh auto   -> première interface ib* (Omni-Path/InfiniBand), sinon interface par défaut
#   myip.sh eno1   -> interface explicite
IF=${1:-auto}
IP=""
if [ "$IF" = auto ]; then
    IF=$(ls /sys/class/net | grep -E '^ib' | head -1)
fi
if [ -n "$IF" ]; then
    IP=$(ip -4 -o addr show dev "$IF" 2>/dev/null | awk '{print $4}' | cut -d/ -f1 | head -1)
fi
if [ -z "$IP" ]; then
    IP=$(hostname -I | awk '{print $1}')
fi
echo "$IP"

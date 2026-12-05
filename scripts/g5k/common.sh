#!/usr/bin/env bash
# Fonctions communes aux scripts de mesure Grid'5000.
# À "sourcer" depuis un noeud d'une réservation OAR (oarsub -I ...).
set -euo pipefail

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)
JAR=${JAR:-$ROOT/target/sysd-make.jar}
JAVA=${JAVA:-java}
JAVA_OPTS=${JAVA_OPTS:--Xms1g -Xmx8g -XX:+UseParallelGC}
# Interface du réseau RAPIDE (Omni-Path / InfiniBand : ib0, ibs1...).
# auto = première interface ib*, sinon interface par défaut (Ethernet).
# Vérifier sur le cluster utilisé avec : ip -4 -o addr
NET_IFACE=${NET_IFACE:-auto}
RSH=${RSH:-oarsh}

[ -f "$JAR" ] || { echo "jar introuvable : $JAR (lancer scripts/build.sh)" >&2; exit 1; }

# Liste des noeuds de la réservation (un par ligne, sans doublon).
nodes() {
    if [ -n "${OAR_NODEFILE:-}" ]; then uniq "$OAR_NODEFILE"; else hostname; fi
}

# Exécute une commande sur un noeud (localement si c'est le noeud courant).
on() {
    local n=$1; shift
    if [ "$n" = "$(hostname)" ] || [ "$n" = "$(hostname -f 2>/dev/null)" ] || [ "$n" = localhost ]; then
        bash -c "$*"
    else
        $RSH "$n" "$*"
    fi
}

# IP du noeud sur l'interface choisie (le home NFS est partagé : le script est visible partout).
node_ip() {
    on "$1" "sh $ROOT/scripts/g5k/myip.sh $NET_IFACE"
}

# Crée results/<date>_<nom>/ sauf si OUT est déjà fixé (run_all_raw.sh regroupe tout).
results_dir() {
    local d=${OUT:-$ROOT/results/$(date +%Y-%m-%d_%H%M%S)_$1}
    mkdir -p "$d"
    echo "$d"
}

# Conserve les paramètres de chaque mesure (cahier de laboratoire / reproductibilité).
write_meta() {
    local dir=$1 name=$2; shift 2
    {
        echo "## $name"
        echo "date: $(date -Iseconds)"
        echo "git_sha: $(git -C "$ROOT" rev-parse HEAD 2>/dev/null || echo none)"
        echo "git_modified_files: $(git -C "$ROOT" status --porcelain 2>/dev/null | wc -l)"
        echo "site: $(hostname -d 2>/dev/null || true)"
        echo "oar_job_id: ${OAR_JOB_ID:-none}"
        echo "nodes: $(nodes | tr '\n' ' ')"
        echo "cpu: $(grep -m1 'model name' /proc/cpuinfo | cut -d: -f2 | xargs) x $(nproc)"
        echo "net_iface: $NET_IFACE"
        echo "java: $($JAVA -version 2>&1 | head -1)"
        echo "java_opts: $JAVA_OPTS"
        echo "params: $*"
        echo
    } >> "$dir/metadata.txt"
}

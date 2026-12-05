#!/usr/bin/env bash
# Compile le fat jar target/sysd-make.jar.
# Si Maven n'est pas installé (cas fréquent sur G5K), il est téléchargé dans ~/opt.
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
MVN_VERSION=3.9.9
if command -v mvn >/dev/null 2>&1; then
    MVN=mvn
else
    MVN=$HOME/opt/apache-maven-$MVN_VERSION/bin/mvn
    if [ ! -x "$MVN" ]; then
        mkdir -p "$HOME/opt"
        curl -fsSL "https://archive.apache.org/dist/maven/maven-3/$MVN_VERSION/binaries/apache-maven-$MVN_VERSION-bin.tar.gz" \
            | tar xz -C "$HOME/opt"
    fi
fi
cd "$ROOT"
"$MVN" -q -B package -DskipTests
ls -l target/sysd-make.jar

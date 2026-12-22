#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
./scripts/build.sh
exec java -Dfile.encoding=UTF-8 -cp out/main com.cafeflow.server.CafeServerApp "$@"

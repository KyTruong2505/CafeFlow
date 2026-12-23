#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
./scripts/mac-build.sh --no-tests
exec java -Dfile.encoding=UTF-8 -cp out/main com.cafeflow.server.CafeServerApp "$@"

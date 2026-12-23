#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
./scripts/mac-build.sh
exec java -Dfile.encoding=UTF-8 -cp out/main:out/test com.cafeflow.TestRunner

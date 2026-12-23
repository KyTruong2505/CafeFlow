#!/usr/bin/env bash
# Build CaféFlow on macOS/Linux (equivalent of win-build.ps1)
set -e
INCLUDE_TESTS=1
if [ "${1:-}" = "--no-tests" ]; then
  INCLUDE_TESTS=0
fi
cd "$(dirname "$0")/.."
mkdir -p out/main
find src -name "*.java" > out/main-sources.txt
javac -encoding UTF-8 -d out/main @out/main-sources.txt
if [ "$INCLUDE_TESTS" -eq 1 ] && [ -d test ]; then
  mkdir -p out/test
  find test -name "*.java" > out/test-sources.txt
  javac -encoding UTF-8 -cp out/main -d out/test @out/test-sources.txt
fi
echo "Build succeeded."

#!/usr/bin/env bash
# Build CaféFlow on macOS/Linux (equivalent of build.ps1)
set -e
cd "$(dirname "$0")/.."
mkdir -p out/main out/test
find src -name "*.java" > out/main-sources.txt
javac -encoding UTF-8 -d out/main @out/main-sources.txt
if [ -d test ]; then
  find test -name "*.java" > out/test-sources.txt
  javac -encoding UTF-8 -cp out/main -d out/test @out/test-sources.txt
fi
echo "Build succeeded."

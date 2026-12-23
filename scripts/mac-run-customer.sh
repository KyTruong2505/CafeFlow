#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
./scripts/mac-build.sh --no-tests
if [ -z "$1" ]; then
  exec java -Dfile.encoding=UTF-8 -cp out/main com.cafeflow.client.CafeCustomerApp
else
  exec java -Dfile.encoding=UTF-8 -cp out/main com.cafeflow.client.CafeCustomerApp --table="$1"
fi

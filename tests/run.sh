#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" app/src/main/java/com/drawcoach/coach/LineAnalyzer.java tests/LineAnalyzerTest.java
java -cp "$tmp" LineAnalyzerTest

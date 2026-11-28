#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" app/src/main/java/com/drawcoach/coach/LineAnalyzer.java app/src/main/java/com/drawcoach/coach/CoachSession.java tests/LineAnalyzerTest.java tests/CoachSessionTest.java
java -cp "$tmp" LineAnalyzerTest
java -cp "$tmp" CoachSessionTest

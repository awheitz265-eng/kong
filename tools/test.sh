#!/usr/bin/env bash
# Compiles the game core with plain javac and runs the headless tests (no Android SDK needed).
set -euo pipefail
cd "$(dirname "$0")/.."
rm -rf build/classes && mkdir -p build/classes
javac -d build/classes core/src/uhrwerk/core/*.java tools/src/uhrwerk/core/*.java tools/src/uhrwerk/tools/*.java
java -Djava.awt.headless=true -cp build/classes uhrwerk.core.SimTest

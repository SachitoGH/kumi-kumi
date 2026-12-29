#!/usr/bin/env bash
# Tests the card generator on the PC (a few seconds).
set -euo pipefail
cd "$(dirname "$0")"
export PATH=~/android/jdk-17.0.21.1+2/bin:$PATH
P=com/sachito/kumikumi; O=build/test; rm -rf $O; mkdir -p $O
javac -encoding UTF-8 -d $O src/$P/{Shape,Puzzle,Generator,Deck,Effort,Code,Run,Board,Patterns}.java test/$P/EngineTest.java
run() { java -cp $O com.sachito.kumikumi.EngineTest "$@"; }
pids=(); for part in cards "levels 0" "levels 1" "levels 2" "random 0" "random 1" "deck 0" "deck 1" runs board codes "paint 0" "paint 1" "paint 2"; do run $part & pids+=($!); done
for p in "${pids[@]}"; do wait "$p"; done # stops here with an error if one part failed

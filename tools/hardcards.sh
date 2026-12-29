#!/usr/bin/env bash
# Finds the hard cards again (res/raw/hard.txt), after a change to Effort or to the levels. About a minute.
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH=~/android/jdk-17.0.21.1+2/bin:$PATH
P=src/com/sachito/kumikumi; O=build/hard; rm -rf $O; mkdir -p $O
javac -encoding UTF-8 -d $O $P/{Shape,Puzzle,Generator,Deck,Effort,Patterns}.java tools/HardCards.java
java -cp $O com.sachito.kumikumi.HardCards res/raw/hard.txt

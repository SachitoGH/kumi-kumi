#!/usr/bin/env bash
# Shows the cards with these numbers and how hard they are: ./tools/card.sh "12 345 678" ...
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH=~/android/jdk-17.0.21.1+2/bin:$PATH
P=src/com/sachito/kumikumi; O=build/card; rm -rf $O; mkdir -p $O
javac -encoding UTF-8 -d $O $P/{Shape,Puzzle,Generator,Deck,Effort,Code}.java tools/Card.java
java -cp $O com.sachito.kumikumi.Card "$@"

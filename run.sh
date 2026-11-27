#!/usr/bin/env bash
set -e
mkdir -p out
javac -d out src/main/java/com/ecosmart/*.java
java -cp out com.ecosmart.EcoSmartServer

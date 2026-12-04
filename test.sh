#!/usr/bin/env bash
# JVM tests of the pure logic (no Android). Usage: ./test.sh [test classes]
# Needs a JDK on PATH. JUnit and Hamcrest are downloaded once into .build/testlibs (sha1-verified).
set -euo pipefail
cd "$(dirname "$0")"
L=".build/testlibs"; mkdir -p "$L"
fetch() { # url name
  [ -f "$L/$2" ] && return 0
  curl -sSfL --max-time 120 -o "$L/$2.part" "$1"; curl -sSfL --max-time 60 -o "$L/$2.sha1" "$1.sha1"
  [ "$(shasum -a 1 "$L/$2.part" | cut -d' ' -f1)" = "$(cut -d' ' -f1 "$L/$2.sha1" | tr -d '[:space:]')" ] || { echo "sha1 mismatch: $2"; rm -f "$L/$2.part"; exit 3; }
  mv "$L/$2.part" "$L/$2"
}
M=https://repo1.maven.org/maven2
fetch "$M/junit/junit/4.13.2/junit-4.13.2.jar" junit.jar
fetch "$M/org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar" hamcrest.jar
CP="$L/junit.jar:$L/hamcrest.jar"
P=src/app/adbwifi/control
PURE=""
for f in Session StartOnBoot KeyValueStore SessionStore TcpTable CountdownFormat NetText BannerText AdbController Lifecycle; do
  [ -f "$P/$f.java" ] && PURE="$PURE $P/$f.java"
done
rm -rf out/test && mkdir -p out/test
javac -encoding UTF-8 -source 8 -target 8 -cp "$CP" -d out/test $PURE $(find test -name '*.java') > out/javac.log 2>&1 \
  || { grep -v '^warning\|^Note' out/javac.log; echo 'javac: compile error'; exit 4; }
if [ $# -gt 0 ]; then CLASSES="$*"; else CLASSES=$(cd test && find . -name '*Test.java' | sed 's#^\./##;s#\.java$##;s#/#.#g' | tr '\n' ' '); fi
java -cp "out/test:$CP" org.junit.runner.JUnitCore $CLASSES

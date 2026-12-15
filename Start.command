#!/bin/sh
set -eu
cd "$(dirname "$0")"
if [ "$(uname -s)" = Darwin ] && /usr/libexec/java_home -F -v 17 >/dev/null 2>&1; then
  export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
fi
java=java
if [ -n "${JAVA_HOME:-}" ]; then java="$JAVA_HOME/bin/java"; fi
if ! "$java" -version >/dev/null 2>&1; then echo "Install Java 17 and set JAVA_HOME."; exit 1; fi
jar=target/lab18-neon-trails-1.0.0.jar
if [ -f pom.xml ] && { [ ! -f "$jar" ] || [ pom.xml -nt "$jar" ] || [ -n "$(find src -type f -newer "$jar" -print -quit)" ]; }; then
  sh ./mvnw clean verify
fi
if [ "$#" -eq 0 ]; then set -- --play; fi
exec "$java" -jar "$jar" "$@"

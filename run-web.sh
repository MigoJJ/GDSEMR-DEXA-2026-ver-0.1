#!/usr/bin/env bash
# GDSEMR-DEXA-2026 : Web Server Launcher (Linux / macOS)
# Run anywhere: java -jar gdsemr-dexa-web-all.jar
set -euo pipefail

PORT="${PORT:-8080}"
JAR_PATH="$(dirname "$0")/gdsemr-web/build/libs/gdsemr-dexa-web-1.0.0-SNAPSHOT-all.jar"

if [ ! -f "$JAR_PATH" ]; then
    echo ">>> Building single executable fat JAR..."
    "$(dirname "$0")/gradlew" :gdsemr-web:fatJar
fi

echo "====================================================================="
echo " GDSEMR-DEXA-2026 : Web Server Starting on Port $PORT"
echo " Access locally at: http://localhost:$PORT"
echo " Access from other PCs in clinic: http://<THIS_PC_IP>:$PORT"
echo "====================================================================="

exec java -jar "$JAR_PATH"

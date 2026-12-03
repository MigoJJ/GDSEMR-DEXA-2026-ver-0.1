@echo off
REM GDSEMR-DEXA-2026 : Web Server Launcher (Windows)
REM Double-click to run on any Windows PC.
setlocal

set PORT=8080
set JAR_PATH=%~dp0gdsemr-web\build\libs\gdsemr-dexa-web-1.0.0-SNAPSHOT-all.jar

if not exist "%JAR_PATH%" (
    echo [INFO] Building single executable fat JAR...
    call "%~dp0gradlew.bat" :gdsemr-web:fatJar
)

echo =====================================================================
echo  GDSEMR-DEXA-2026 : Web Server Starting on Port %PORT%
echo  Access locally at: http://localhost:%PORT%
echo  Access from other PCs in clinic: http://^<THIS_PC_IP^>:%PORT%
echo =====================================================================

java -jar "%JAR_PATH%"
pause

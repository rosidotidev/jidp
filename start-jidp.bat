@echo off
rem Starts jidp (the Identity Provider) on http://127.0.0.1:9000.
rem If it is already running, it is stopped first. Close this window or press Ctrl+C to stop it.
title jidp - Identity Provider (port 9000)
cd /d "%~dp0"
echo Stopping whatever is listening on port 9000...
powershell -NoProfile -Command "Get-NetTCPConnection -LocalPort 9000 -State Listen -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }"
timeout /t 2 /nobreak >nul
if not exist target\jidp-0.0.1-SNAPSHOT.jar (
  echo Building jidp...
  call mvnw.cmd -q -B package -DskipTests || goto :error
)
echo Starting jidp on http://127.0.0.1:9000 ...
java -jar target\jidp-0.0.1-SNAPSHOT.jar
goto :eof

:error
echo Build failed.
pause

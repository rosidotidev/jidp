@echo off
rem Starts the Angular "Hello jidp" demo on http://127.0.0.1:4201.
rem jidp must be running (start-jidp.bat). If the demo is already running, it is stopped first.
title Hello jidp demo (port 4201)
cd /d "%~dp0clients\angular-hello"
echo Stopping whatever is listening on port 4201...
powershell -NoProfile -Command "Get-NetTCPConnection -LocalPort 4201 -State Listen -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }"
timeout /t 2 /nobreak >nul
if not exist node_modules (
  echo Installing packages...
  call npm install || goto :error
)
echo Starting the demo on http://127.0.0.1:4201  (login: hello-user / hello-password)
call npx ng serve
goto :eof

:error
echo npm install failed.
pause

@echo off
rem Starts the Angular admin app (clients and users of jidp) on http://127.0.0.1:4200.
rem jidp must be running (start-jidp.bat). If the app is already running, it is stopped first.
title jidp admin app (port 4200)
cd /d "%~dp0clients\jidp-admin"
echo Stopping whatever is listening on port 4200...
powershell -NoProfile -Command "Get-NetTCPConnection -LocalPort 4200 -State Listen -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }"
timeout /t 2 /nobreak >nul
if not exist node_modules (
  echo Installing packages...
  call npm install || goto :error
)
echo Starting the admin app on http://127.0.0.1:4200  (login: admin / admin-password)
call npx ng serve
goto :eof

:error
echo npm install failed.
pause

@echo off
chcp 65001 >nul
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Java 21 is required. Install it from https://adoptium.net and start again.
  pause
  exit /b 1
)

rem Starts the server if needed, opens a Cloudflare tunnel and builds the APK with its address
rem (infra\Start-Tunnel.ps1). Phones on any network can then use the app.
title FermApp - Tunnel (do not close)
powershell -NoProfile -ExecutionPolicy Bypass -File "infra\Start-Tunnel.ps1" %*
pause

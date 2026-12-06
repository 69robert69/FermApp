@echo off
chcp 65001 >nul
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Java 21 is required. Install it from https://adoptium.net and start again.
  pause
  exit /b 1
)

rem Starts the FermApp Windows app. It uses the online server (fermapp.apiUrl in gradle.properties).
rem The first start downloads the Gradle dependencies and takes a few minutes.
echo Starting FermApp for Windows...
call gradlew.bat :composeApp:run --console=plain -q
if errorlevel 1 pause

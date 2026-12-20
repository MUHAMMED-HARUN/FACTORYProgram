@echo off
chcp 65001 >nul
set PORT=%1
if "%PORT%"=="" set PORT=8080
echo Starting Factory Production Monitor (Java Backend + Frontend) on http://localhost:%PORT%
start "" "http://localhost:%PORT%"
powershell -ExecutionPolicy Bypass -File "%~dp0backend\run.ps1" -Port %PORT%

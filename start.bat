@echo off
chcp 65001 >nul
set PORT=%1
if "%PORT%"=="" set PORT=8080

for /f "usebackq delims=" %%I in (`powershell -NoProfile -Command "(Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' -and $_.InterfaceAlias -notlike '*vEthernet*' } | Select-Object -First 1 -ExpandProperty IPAddress)"`) do set LAN_IP=%%I

echo ================================================================
echo   Factory Production Monitor (Java Backend + Frontend)
echo   Local : http://localhost:%PORT%
if not "%LAN_IP%"=="" echo   LAN   : http://%LAN_IP%:%PORT%
echo ================================================================
start "" "http://localhost:%PORT%"
powershell -ExecutionPolicy Bypass -File "%~dp0backend\run.ps1" -Port %PORT%

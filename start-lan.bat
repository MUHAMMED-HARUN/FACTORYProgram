@echo off
chcp 65001 >nul
setlocal

set JAVA_PORT=%1
if "%JAVA_PORT%"=="" set JAVA_PORT=8080
set LAN_PORT=%2
if "%LAN_PORT%"=="" set LAN_PORT=8000

echo ================================================================
echo   نظام مراقبة إنتاج المصنع — تشغيل الشبكة المحلية (LAN)
echo ================================================================
echo   1) تشغيل سيرفر Java الداخلي على المنفذ %JAVA_PORT% ...
start "Enventory Java Backend" /min powershell -ExecutionPolicy Bypass -File "%~dp0backend\run.ps1" -Port %JAVA_PORT%

echo   2) انتظار جاهزية سيرفر Java ...
timeout /t 2 /nobreak >nul

echo   3) فتح الواجهة وتشغيل جسر الشبكة المحلية على المنفذ %LAN_PORT% ...
start "" "http://localhost:%LAN_PORT%"
python "%~dp0lan_server.py" --dir "%~dp0frontend" --port %LAN_PORT% --java-url "http://127.0.0.1:%JAVA_PORT%"

@echo off
title VoiceVault / GhostPrint Full-Stack Launcher
echo ======================================================================
echo   Launching VoiceVault / GhostPrint (Backend :8080 + Frontend :5173)
echo ======================================================================
echo.
echo Ensure MySQL 8.x is running on localhost:3306 (DB: voicevault_ghostprint_db).
echo Default credentials: root / root (override via DB_USERNAME / DB_PASSWORD).
echo.

cd /d "%~dp0"
set DB_PASSWORD=Raichurtokurdi@2004

echo [1/2] Starting Spring Boot Backend on http://localhost:8080 ...
start "VoiceVault-GhostPrint-Backend" cmd /k "cd /d "%~dp0backend" && mvn -o spring-boot:run"

echo [2/2] Starting Vite React Frontend on http://localhost:5173 ...
start "VoiceVault-GhostPrint-Frontend" cmd /k "cd /d "%~dp0frontend" && npm run dev"

echo.
echo Both servers are starting in separate windows!
echo Demo Login: demo@voicevault.ai / Demo@123
echo Admin Login: admin@voicevault.ai / Admin@123
echo Silent Duress Test Phrase: Crimson-Shadow-River
echo.
pause

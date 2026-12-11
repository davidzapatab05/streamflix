@echo off
chcp 65001 >nul
title StreamFlix Full-Stack — React + shadcn/ui + Java 21 + SQLite
cd /d "%~dp0"

echo ==========================================================================
echo   INICIANDO STREAMFLIX FULL-STACK (WINDOWS 11)
echo   1. Backend  : Java 21 REST API + SQLite 3 (http://127.0.0.1:8080)
echo   2. Frontend : React + Tailwind + shadcn/ui (http://localhost:5173)
echo ==========================================================================

start "StreamFlix Backend (Java 21 + SQLite)" cmd /k "cd /d "%~dp0streamflix-recommender" && java -Dfile.encoding=UTF-8 -cp "build\classes;lib\sqlite-jdbc.jar" com.streamflix.web.StreamFlixWebServer 8080"

timeout /t 3 /nobreak >nul

start "StreamFlix Frontend (React + shadcn/ui)" cmd /k "cd /d "%~dp0streamflix-frontend" && npm run dev"

timeout /t 3 /nobreak >nul
start "" "http://localhost:5173"

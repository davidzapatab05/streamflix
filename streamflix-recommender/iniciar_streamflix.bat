@echo off
chcp 65001 >nul
title StreamFlix IA — Servidor Java 21 (SENATI PIAD-428)
cd /d "%~dp0"

echo ==========================================================================
echo   Compilando StreamFlix IA (Java 21)...
echo ==========================================================================
if not exist "build\classes" mkdir "build\classes"

dir /s /b "src\main\java\*.java" > sources.txt
javac -encoding UTF-8 -d "build\classes" @sources.txt
if errorlevel 1 (
    echo [ERROR] Fallo la compilacion Java. Verifica que JDK 17/21 este instalado.
    del sources.txt 2>nul
    pause
    exit /b 1
)
del sources.txt 2>nul

echo.
echo [OK] Compilacion exitosa. Abriendo http://localhost:8080 en tu navegador...
start "" "http://localhost:8080"
java -Dfile.encoding=UTF-8 -cp "build\classes" com.streamflix.web.StreamFlixWebServer 8080 web
pause

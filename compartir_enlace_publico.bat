@echo off
chcp 65001 >nul
title StreamFlix — Enlace Publico HTTPS (Cloudflare Tunnel)
cd /d "%~dp0"

echo ==========================================================================
echo   GENERANDO ENLACE PUBLICO HTTPS PARA TU PROFESORA...
echo   (Asegurate de tener abierto iniciar_fullstack.bat en puerto 5173)
echo ==========================================================================
echo.
"%~dp0cloudflared.exe" tunnel --url http://127.0.0.1:5173
pause

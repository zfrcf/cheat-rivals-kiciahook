@echo off
chcp 65001 >nul
title Correctif Switch (LAN)
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0installeur\Corriger-Switch-LAN.ps1"
if errorlevel 1 ( pause & exit /b 1 )
echo.
echo === Pare-feu : Windows va demander l'autorisation administrateur ===
powershell -NoProfile -Command "Start-Process powershell -Verb RunAs -Wait -ArgumentList '-NoProfile -ExecutionPolicy Bypass -File \"%~dp0installeur\Pare-feu.ps1\"'"
echo.
echo === Termine. Relance C:\MinecraftServeur\Lancer-serveur.bat ===
pause

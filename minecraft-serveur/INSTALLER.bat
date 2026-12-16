@echo off
chcp 65001 >nul
title Installation du serveur Minecraft
cd /d "%~dp0"
echo === Installation du serveur Minecraft (Java + Bedrock + Menu Troll) ===
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0installeur\Installer-Serveur.ps1"
if errorlevel 1 (
  echo.
  echo *** ERREUR pendant l'installation. Envoie-moi le texte ci-dessus ou le fichier C:\MinecraftServeur\installation.log ***
  pause
  exit /b 1
)
echo.
echo === Ouverture des ports dans le pare-feu (Windows va demander l'autorisation administrateur) ===
powershell -NoProfile -Command "Start-Process powershell -Verb RunAs -Wait -ArgumentList '-NoProfile -ExecutionPolicy Bypass -File \"%~dp0installeur\Pare-feu.ps1\"'"
echo.
echo === Termine ! Lance C:\MinecraftServeur\Lancer-serveur.bat puis tape : op TonPseudo ===
pause

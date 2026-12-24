@echo off
chcp 65001 >nul
title Mirage Visuals
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0Installer-Mirage.ps1"
if not exist "%~dp0Installer-Mirage.ps1" pause

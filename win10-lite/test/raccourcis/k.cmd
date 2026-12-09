@echo off
mkdir C:\W10LKeys 2>nul
copy /y "%~dp0k.ps1" C:\W10LKeys\ >nul
powershell.exe -NoProfile -ExecutionPolicy Bypass -File C:\W10LKeys\k.ps1

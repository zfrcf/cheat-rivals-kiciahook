@echo off
mkdir C:\W10LKeys 2>nul
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0t.ps1"

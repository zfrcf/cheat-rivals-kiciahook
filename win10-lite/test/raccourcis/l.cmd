@echo off
"C:\Program Files\LiteStart\LiteStart.exe" -quit
timeout /t 3 /nobreak >nul
taskkill /f /im LiteStart.exe >nul 2>&1
copy /y "%~dp0LiteStart.exe" "C:\Program Files\LiteStart\LiteStart.exe"
schtasks /Run /TN \Win10Lite\LiteStart
timeout /t 5 /nobreak >nul
call "%~dp0k.cmd"

@echo off
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0PARAR_DEMO_WINDOWS.ps1"
pause

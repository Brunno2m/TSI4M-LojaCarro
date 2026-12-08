@echo off
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0INICIAR_AUDITORIA_AWS.ps1"
if errorlevel 1 echo Verifique o erro acima.
pause

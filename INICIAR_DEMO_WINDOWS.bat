@echo off
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0INICIAR_DEMO_WINDOWS.ps1"
if errorlevel 1 (
  echo.
  echo A execucao falhou. Confira a mensagem de erro acima.
)
pause

@echo off
cd /d "%~dp0"
set "PORT=%~1"
if not defined PORT set "PORT=COM6"
echo Simulador de bancada na porta %PORT%
python simulador_osl.py --port %PORT% --baud 115200 --scenario normal --quantity 10 --auto-connect
if errorlevel 1 pause

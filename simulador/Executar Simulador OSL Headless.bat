@echo off
cd /d "%~dp0"
set "PORT=%~1"
if not defined PORT set "PORT=COM6"
python simulador_osl.py --port %PORT% --baud 115200 --scenario normal --quantity 10 --headless --record sessoes\ultima-sessao.jsonl
if errorlevel 1 pause

@echo off
cd /d "%~dp0"
python simulador_osl.py --port COM6 --baud 115200 --scenario normal_rapido --headless --record sessoes\ultima-sessao.jsonl
if errorlevel 1 pause

@echo off
setlocal

cd /d "%~dp0"
set "JAVA=%ProgramFiles%\Amazon Corretto\jdk1.8.0_492\bin\javaw.exe"
if not exist "%JAVA%" set "JAVA=javaw.exe"

set "LEGACY=C:\OSLMeter3001A_V3.0\OSLMeter3001A_V3.0.jar"
set "CP=%~dp0serial-compat.jar;%~dp0lib\jSerialComm-2.11.4.jar;%LEGACY%"

"%JAVA%" -cp "%CP%" Interfaces.telas.TelaLeitura
endlocal

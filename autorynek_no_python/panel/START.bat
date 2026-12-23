@echo off
cd /d "%~dp0"
java -version >nul 2>&1
if errorlevel 1 (echo Nie znaleziono Java. Panel wymaga Java 17 lub nowszej. & pause & exit /b 1)
java Server
pause

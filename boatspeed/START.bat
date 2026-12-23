@echo off
cd /d "%~dp0"
title boatspeed - lokalny panel
echo === boatspeed panel ===
where java >nul 2>nul
if errorlevel 1 (
  echo BLAD: Nie znaleziono java. Zainstaluj JDK 21 i dodaj je do PATH.
  pause
  exit /b 1
)
where javac >nul 2>nul
if errorlevel 1 (
  echo BLAD: Nie znaleziono javac. Potrzebne jest JDK 21, nie samo JRE.
  pause
  exit /b 1
)
echo Kompilowanie Server.java...
javac -encoding UTF-8 Server.java
if errorlevel 1 (
  echo BLAD kompilacji Server.java.
  pause
  exit /b 1
)
echo Uruchamianie panelu na http://localhost:8765/
java Server
if errorlevel 1 (
  echo Serwer zakonczyl dzialanie z bledem.
  pause
)

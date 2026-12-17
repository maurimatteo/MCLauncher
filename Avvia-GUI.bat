@echo off
setlocal
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo Errore: serve un JDK Java 21 o successivo con javac nel PATH.
  pause
  exit /b 1
)
if not exist build mkdir build
javac -encoding UTF-8 -d build MCLauncherGUI.java
if errorlevel 1 (
  echo Compilazione non riuscita.
  pause
  exit /b 1
)
java -cp build MCLauncherGUI "%~dp0"

@echo off
chcp 65001 >nul
cd /d "%~dp0\.."
javac -encoding UTF-8 -cp "fase2\lib\*" -d "fase2\out" fase2\src\gasolinera\*.java fase2\src\gasolinera\modelo\*.java
if errorlevel 1 goto fin
java -Dfile.encoding=UTF-8 -cp "fase2\lib\*;fase2\out" gasolinera.VentanaGasolinera
:fin
pause

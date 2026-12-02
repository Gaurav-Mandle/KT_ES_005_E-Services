@echo off
setlocal
if not exist bin mkdir bin
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -cp "lib\mysql-connector-j-9.7.0.jar" -d bin @sources.txt
set EXIT_CODE=%ERRORLEVEL%
del sources.txt
if %EXIT_CODE% neq 0 (
    echo Build failed!
    exit /b %EXIT_CODE%
)
echo Build succeeded! Classes output to bin\

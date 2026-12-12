@echo off
setlocal
cd /d "%~dp0"

set "MAVEN=%~dp0apache-maven-3.9.11\bin\mvn.cmd"
if not exist "%MAVEN%" set "MAVEN=mvn.cmd"

call "%MAVEN%" javafx:run
if errorlevel 1 (
    echo.
    echo Stock News Agent failed to start.
    pause
)
endlocal

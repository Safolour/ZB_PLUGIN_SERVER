@echo off
setlocal
cd /d "%~dp0"
set "JAVA_EXE=java.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if not exist "template\mods\zombies-lib.jar" (
    echo Build and deploy Zombies first.
    exit /b 1
)
if not exist "tools\sqlite-jdbc.jar" (
    echo Deploy the room tool dependencies first.
    exit /b 1
)
"%JAVA_EXE%" -cp "template\mods\zombies-lib.jar;tools\sqlite-jdbc.jar" zb.lib.instance.InstanceCommand %*
exit /b %ERRORLEVEL%

@echo off
setlocal
cd /d "%~dp0"
set "JAVA_EXE=java.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if not exist "world\level.dat" (
    echo The lobby map is missing: world\level.dat
    exit /b 1
)
if not exist "fabric-server-launch.jar" (
    echo The Minecraft 1.21.8 Fabric launcher is missing.
    exit /b 1
)
if not exist "mods\zombies-lib.jar" (
    echo Build and deploy zombies-lib.jar before starting the server.
    exit /b 1
)
if not exist "mods\zombies-lobby.jar" (
    echo Build and deploy zombies-lobby.jar before starting the server.
    exit /b 1
)
"%JAVA_EXE%" -Xms1G -Xmx2G -jar fabric-server-launch.jar nogui
exit /b %ERRORLEVEL%

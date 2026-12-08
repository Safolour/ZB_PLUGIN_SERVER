@echo off
setlocal
cd /d "%~dp0"
set "JAVA_EXE=java.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
"%JAVA_EXE%" -Xms128M -Xmx4G -jar server.jar nogui
exit /b %ERRORLEVEL%

@echo off
setlocal
cd /d "%~dp0"
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
"%JAVA%" -version >nul 2>&1
if errorlevel 1 (
  echo Install Java 17 and set JAVA_HOME.
  goto fail
)
set "JAR=target\lab18-neon-trails-1.0.0.jar"
if exist pom.xml (
  call mvnw.cmd -q verify
  if errorlevel 1 goto fail
)
if "%~1"=="" (
  "%JAVA%" -jar "%JAR%" --play
) else (
  "%JAVA%" -jar "%JAR%" %*
)
if errorlevel 1 goto fail
exit /b 0
:fail
pause
exit /b 1

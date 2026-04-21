@echo off
@REM Maven Wrapper — runs Maven without a global mvn install (uses .mvn/wrapper/maven-wrapper.jar).
setlocal
cd /d "%~dp0"
set "MAVEN_PROJECTBASEDIR=%CD%"

if not exist "%MAVEN_PROJECTBASEDIR%\.mvn\wrapper\maven-wrapper.jar" (
  echo [ERROR] Missing "%MAVEN_PROJECTBASEDIR%\.mvn\wrapper\maven-wrapper.jar"
  exit /b 1
)

if "%JAVA_HOME%"=="" (
  where java >nul 2>&1
  if errorlevel 1 (
    echo [ERROR] JAVA_HOME is not set and java.exe is not on PATH.
    echo Install a JDK 17+ and set JAVA_HOME, or add java to PATH.
    exit /b 1
  )
  set "JAVACMD=java"
) else (
  if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [ERROR] JAVA_HOME is invalid: "%JAVA_HOME%"
    exit /b 1
  )
  set "JAVACMD=%JAVA_HOME%\bin\java.exe"
)

set "WRAPPER_JAR=%MAVEN_PROJECTBASEDIR%\.mvn\wrapper\maven-wrapper.jar"
"%JAVACMD%" -classpath "%WRAPPER_JAR%" "-Dmaven.multiModuleProjectDirectory=%MAVEN_PROJECTBASEDIR%" org.apache.maven.wrapper.MavenWrapperMain %*
exit /b %ERRORLEVEL%

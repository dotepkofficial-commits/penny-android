@echo off
setlocal
set APP_HOME=%~dp0
set WRAPPER_JAR=%APP_HOME%gradle\wrapper\gradle-wrapper.jar
if not exist "%WRAPPER_JAR%" (
  where gradle >nul 2>nul
  if %ERRORLEVEL%==0 (
    gradle %*
    exit /b %ERRORLEVEL%
  ) else (
    echo ERROR: gradle-wrapper.jar not found and system gradle is not installed.
    exit /b 1
  )
)
java -Xmx64m -Xms64m -classpath "%WRAPPER_JAR%" org.gradle.wrapper.GradleWrapperMain %*

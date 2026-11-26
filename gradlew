#!/bin/sh
# Minimal POSIX Gradle wrapper launcher.
# Run `gradle wrapper --gradle-version 8.9` if gradle-wrapper.jar is not present locally.
APP_HOME=$(cd "$(dirname "$0")" && pwd -P)
WRAPPER_JAR="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"
if [ ! -f "$WRAPPER_JAR" ]; then
  if command -v gradle >/dev/null 2>&1; then
    exec gradle "$@"
  else
    echo "ERROR: gradle-wrapper.jar not found and system 'gradle' is not installed." >&2
    echo "Run 'gradle wrapper --gradle-version 8.9' or open the project in Android Studio." >&2
    exit 1
  fi
fi
exec "${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xmx64m -Xms64m -classpath "$WRAPPER_JAR" org.gradle.wrapper.GradleWrapperMain "$@"

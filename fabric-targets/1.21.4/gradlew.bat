@rem Isolated wrapper for the Packport 1.21.4 target.
@echo off
set "APP_HOME=%~dp0"

"%JAVA_HOME%\bin\java.exe" %JAVA_OPTS% %GRADLE_OPTS% -Dorg.gradle.appname=gradlew -classpath "%APP_HOME%gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*

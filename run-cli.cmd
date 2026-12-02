@echo off
rem Starts the console client from the project folder.
rem The server (Main) must be running, and the jar must be built first:  .\mvnw.cmd -DskipTests package
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java"
"%JAVA%" -Dloader.main=com.fitnessclub.fitnessclubbackend.client.FitnessClubCliClient -cp target\fitness-club-backend-0.0.1-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher %*
@echo off
:: Build.bat - Build the Ryause Minecraft client
:: Usage: Build [gradlew arguments]
::
:: Example: Build.bat
:: Example: Build.bat --rerun-tasks

cd /d "%~dp0"
.\gradlew.bat buildBeta %*
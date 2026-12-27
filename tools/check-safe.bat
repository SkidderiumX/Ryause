@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0check-safe.ps1" %*
exit /b %ERRORLEVEL%

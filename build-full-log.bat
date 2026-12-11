@echo off
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-full-log.ps1"
exit /b %ERRORLEVEL%

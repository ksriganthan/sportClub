@echo off
rem Startet start.ps1 unabhaengig von der PowerShell-Ausfuehrungsrichtlinie
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start.ps1" %*

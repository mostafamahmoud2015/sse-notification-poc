@echo off
:: Wrapper so double-click / cmd users still work.
:: All real logic lives in be.ps1 (PowerShell handles Ctrl+C + process cleanup correctly).
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0be.ps1" %*

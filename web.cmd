@echo off
setlocal EnableExtensions
title SSE Frontend
cd /d "%~dp0"

if not exist "frontend\package.json" (
  echo [ERROR] frontend\package.json not found. Run this script from the SSE project root.
  exit /b 1
)

cd /d "%~dp0frontend"

echo.
echo === SSE Frontend - full run ===
echo   Directory: %CD%
echo.

where node >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Node.js not found. Install Node.js LTS and ensure ^`node^` is on PATH.
  echo        https://nodejs.org/
  exit /b 1
)

where npm >nul 2>&1
if errorlevel 1 (
  echo [ERROR] npm not found. Reinstall Node.js LTS.
  exit /b 1
)

echo [1/4] Node:
node -v
REM npm is npm.cmd on Windows; must use CALL or the rest of this script never runs.
call npm -v
if errorlevel 1 exit /b 1

echo.
echo [2/4] Clean optional caches (safe^)...
if exist "node_modules\.cache" rmdir /s /q "node_modules\.cache" 2>nul

echo.
echo [3/4] npm install (all dependencies^)...
set "NODE_ENV=development"
call npm install --no-audit --no-fund
if errorlevel 1 (
  echo.
  echo [ERROR] npm install failed. If you see native build errors (e.g. lmdb^), try Node.js x64 LTS
  echo         or complete Visual Studio C++ build tools, then run web.cmd again.
  exit /b 1
)

echo.
echo [4/4] Angular dev server - http://localhost:4200/ (Ctrl+C to stop^)...
echo.
if exist "node_modules\.bin\ng.cmd" (
  call node_modules\.bin\ng.cmd serve --host 0.0.0.0 --port 4200 %*
) else (
  call npm run start -- %*
)
set "EXIT=%ERRORLEVEL%"
cd /d "%~dp0"
exit /b %EXIT%

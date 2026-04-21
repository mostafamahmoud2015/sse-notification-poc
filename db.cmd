@echo off
setlocal EnableExtensions
title SSE PostgreSQL (Docker)
cd /d "%~dp0"

if not exist "docker-compose.yml" (
  echo [ERROR] docker-compose.yml not found.
  exit /b 1
)

where docker >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Docker is not installed or not on PATH.
  echo Install Docker Desktop: https://docs.docker.com/desktop/
  exit /b 1
)

docker info >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Docker Engine is not running ^(Docker Desktop stopped or still starting^).
  echo Start Docker Desktop from the Start menu, wait until it reports "Engine running", then run db.cmd again.
  exit /b 1
)

echo Starting PostgreSQL (localhost:5432, database app, user app^)...
docker compose up -d
if errorlevel 1 exit /b 1

echo.
echo Waiting for database to accept connections...
set /a n=0
:waitloop
docker compose exec -T postgres pg_isready -U app -d app >nul 2>&1
if not errorlevel 1 goto ready
set /a n+=1
if %n% GEQ 30 (
  echo [WARN] Postgres is slow to start. Check: docker compose logs postgres
  exit /b 0
)
timeout /t 1 /nobreak >nul
goto waitloop

:ready
echo [OK] PostgreSQL is ready.
docker compose ps
exit /b 0

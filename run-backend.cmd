@echo off
setlocal
cd /d "%~dp0backend"
call mvnw.cmd spring-boot:run %*

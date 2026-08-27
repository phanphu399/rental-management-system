@echo off
title Rental Management System
echo ========================================
echo   Rental Management System - Starting
echo ========================================
echo.

:: 1. Start PostgreSQL if not running
echo [1/3] Checking PostgreSQL...
docker ps --filter "name=rental-postgres" --format "{{.Names}}" | findstr "rental-postgres" >nul 2>&1
if %errorlevel%==0 (
    echo       PostgreSQL is already running.
) else (
    echo       Starting PostgreSQL...
    docker compose -f docker\docker-compose.yml up -d
    echo       Waiting for PostgreSQL to be ready...
    timeout /t 5 /nobreak >nul
)
echo.

:: 2. Start Backend
echo [2/3] Starting Backend (port 8080)...
start "Rental-Backend" cmd /k "cd /d %~dp0backend && .\mvnw spring-boot:run"
echo.

:: 3. Start Frontend
echo [3/3] Starting Frontend (port 5173)...
start "Rental-Frontend" cmd /k "cd /d %~dp0frontend && npm run dev"
echo.

echo ========================================
echo   All services are starting!
echo   Backend:  http://localhost:8080
echo   Frontend: http://localhost:5173
echo ========================================
echo.
echo Press any key to close this window...
pause >nul

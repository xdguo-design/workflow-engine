@echo off
echo Starting Workflow Engine...
echo.

echo [1/2] Starting Backend (Spring Boot)...
start "Workflow Backend" cmd /c "mvn spring-boot:run -Dmaven.test.skip=true"

echo [2/2] Starting Frontend (Vite)...
cd frontend
start "Workflow Frontend" cmd /c "npm run dev"
cd ..

echo.
echo Both services are starting...
echo - Backend: http://localhost:8080/
echo - Frontend: http://localhost:5173/
echo.
pause

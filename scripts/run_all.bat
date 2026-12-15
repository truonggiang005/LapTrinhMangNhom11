@echo off
rem Mo 4 cua so server + 1 cua so Load Balancer
cd /d "%~dp0.."
start "SERVER_1" cmd /k scripts\run_server.bat 1
start "SERVER_2" cmd /k scripts\run_server.bat 2
start "SERVER_3" cmd /k scripts\run_server.bat 3
start "SERVER_4" cmd /k scripts\run_server.bat 4
timeout /t 6 /nobreak >nul
start "LOAD_BALANCER" cmd /k scripts\run_lb.bat

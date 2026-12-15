@echo off
rem Mo 4 cua so server + 1 cua so Load Balancer
cd /d "%~dp0.."
start "SERVER_1" cmd /k scripts\run_server1.bat
start "SERVER_2" cmd /k scripts\run_server2.bat
start "SERVER_3" cmd /k scripts\run_server3.bat
start "SERVER_4" cmd /k scripts\run_server4.bat
timeout /t 6 /nobreak >nul
start "LOAD_BALANCER" cmd /k scripts\run_lb.bat

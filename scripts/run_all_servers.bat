@echo off
chcp 65001 > nul
pushd "%~dp0.."
echo ==============================================================
echo KHOI DONG CUM 4 MAY CHU DA SERVER (4 CONG DOC LAP)
echo - Load Balancer : 127.0.0.1:9000
echo - Server 1      : 127.0.0.1:9001 (Sync 9101, exam_db_1)
echo - Server 2      : 127.0.0.1:9002 (Sync 9102, exam_db_2)
echo - Server 3      : 127.0.0.1:9003 (Sync 9103, exam_db_3)
echo - Server 4      : 127.0.0.1:9004 (Sync 9104, exam_db_4)
echo ==============================================================

if not exist "modules\server\target\server-1.0.0.jar" (
    echo [LOI] Chua co file modules\server\target\server-1.0.0.jar!
    echo Hay chay .\mvnw.cmd -q clean package truoc khi khoi dong.
    popd
    pause
    exit /b 1
)

start "Exam Server 1 (Port 9001 + LB 9000)" cmd /c "call scripts\run_server_1.bat"
timeout /t 2 /nobreak > nul
start "Exam Server 2 (Port 9002)" cmd /c "call scripts\run_server_2.bat"
start "Exam Server 3 (Port 9003)" cmd /c "call scripts\run_server_3.bat"
start "Exam Server 4 (Port 9004)" cmd /c "call scripts\run_server_4.bat"

echo Da mo 4 cua so Server (9001..9004). Co the chay scripts\run_client.bat de ket noi.
popd
if /i "%~1"=="--no-pause" exit /b 0
pause

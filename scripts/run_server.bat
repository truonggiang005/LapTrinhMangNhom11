@echo off
chcp 65001 >nul
if "%1"=="" (
  echo Cach dung: run_server.bat ^<so server 1..4^>
  exit /b 1
)
cd /d "%~dp0.."
java -Dfile.encoding=UTF-8 -cp "target\classes;target\lib\*" vn.edu.hau.exam.lite.server.NodeServer %1

@echo off
chcp 65001 > nul
pushd "%~dp0.."
title Hệ Thống Thi Trực Tuyến - Máy Chủ 2 (Cổng 9002)
echo ==============================================================
echo Đang khởi động Máy Chủ 2 (Cổng 9002, Sync 9102, DB exam_db_2)...
echo ==============================================================
java -jar modules/server/target/server-1.0.0.jar 2
set "EXIT_CODE=%ERRORLEVEL%"
popd
if /i "%~1"=="--no-pause" exit /b %EXIT_CODE%
pause

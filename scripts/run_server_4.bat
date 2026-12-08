@echo off
chcp 65001 > nul
pushd "%~dp0.."
title Hệ Thống Thi Trực Tuyến - Máy Chủ 4 (Cổng 9004)
echo ==============================================================
echo Đang khởi động Máy Chủ 4 (Cổng 9004, Sync 9104, DB exam_db_4)...
echo ==============================================================
java -jar modules/server/target/server-1.0.0.jar 4
set "EXIT_CODE=%ERRORLEVEL%"
popd
if /i "%~1"=="--no-pause" exit /b %EXIT_CODE%
pause

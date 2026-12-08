@echo off
chcp 65001 > nul
pushd "%~dp0.."
title Hệ Thống Thi Trực Tuyến - Máy Chủ 3 (Cổng 9003)
echo ==============================================================
echo Đang khởi động Máy Chủ 3 (Cổng 9003, Sync 9103, DB exam_db_3)...
echo ==============================================================
java -jar modules/server/target/server-1.0.0.jar 3
set "EXIT_CODE=%ERRORLEVEL%"
popd
if /i "%~1"=="--no-pause" exit /b %EXIT_CODE%
pause

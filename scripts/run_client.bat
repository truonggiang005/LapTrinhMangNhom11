@echo off
chcp 65001 > nul
pushd "%~dp0.."
title Hệ Thống Thi Trực Tuyến Đa Máy Chủ
echo ==============================================================
echo Đang mở Giao diện Ứng dụng Client (Swing UI)...
echo ==============================================================
java -jar modules/client/client-ui/target/client-ui-1.0.0.jar
set "EXIT_CODE=%ERRORLEVEL%"
popd
if /i "%~1"=="--no-pause" exit /b %EXIT_CODE%
pause

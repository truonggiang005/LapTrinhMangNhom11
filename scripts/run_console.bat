@echo off
chcp 65001 >nul
cd /d "%~dp0.."
java -Dfile.encoding=UTF-8 -cp "target\classes;target\lib\*" vn.edu.hau.exam.lite.client.ConsoleClient %1

@echo off
chcp 65001 >nul
cd /d "%~dp0.."
set "MVN_CMD=mvn"
where mvn >nul 2>nul
if errorlevel 1 (
  if exist "D:\App\IntelliJ IDEA 2025.2.5\plugins\maven\lib\maven3\bin\mvn.cmd" (
    set "MVN_CMD=D:\App\IntelliJ IDEA 2025.2.5\plugins\maven\lib\maven3\bin\mvn.cmd"
  ) else if exist "%ProgramFiles%\JetBrains\IntelliJ IDEA 2025.2.4\plugins\maven\lib\maven3\bin\mvn.cmd" (
    set "MVN_CMD=%ProgramFiles%\JetBrains\IntelliJ IDEA 2025.2.4\plugins\maven\lib\maven3\bin\mvn.cmd"
  )
)
call "%MVN_CMD%" -q clean package
if errorlevel 1 (echo BUILD THAT BAI & exit /b 1)
echo BUILD THANH CONG

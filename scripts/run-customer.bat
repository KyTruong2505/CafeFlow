@echo off
chcp 65001 >nul
pushd "%~dp0.."
powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\build.ps1"
if errorlevel 1 (
    popd
    exit /b 1
)
set TABLE_CODE=%~1
if "%TABLE_CODE%"=="" set TABLE_CODE=B01
java -Dfile.encoding=UTF-8 -cp "out\main" com.cafeflow.client.CafeClientApp --customer=%TABLE_CODE%
popd

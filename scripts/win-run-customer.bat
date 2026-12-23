@echo off
chcp 65001 >nul
pushd "%~dp0.."
powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\win-build.ps1" -NoTests
if errorlevel 1 (
    popd
    exit /b 1
)
if "%~1"=="" (
    java -Dfile.encoding=UTF-8 -cp "out\main" com.cafeflow.client.CafeCustomerApp
) else (
    java -Dfile.encoding=UTF-8 -cp "out\main" com.cafeflow.client.CafeCustomerApp --table=%~1
)
popd

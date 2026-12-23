$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new()
$Root = Split-Path -Parent $PSScriptRoot
& (Join-Path $PSScriptRoot "win-build.ps1") -IncludeTests
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

Push-Location $Root
try {
    & java "-Dfile.encoding=UTF-8" -cp "out\main;out\test" com.cafeflow.TestRunner
    exit $LASTEXITCODE
} finally {
    Pop-Location
}

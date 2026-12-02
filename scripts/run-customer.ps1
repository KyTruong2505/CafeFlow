param([string]$Table = "B01")
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
& (Join-Path $PSScriptRoot "build.ps1") -IncludeTests:$false
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

Push-Location $Root
try {
    & java "-Dfile.encoding=UTF-8" -cp "out\main" com.cafeflow.client.CafeClientApp "--customer=$Table" @args
    exit $LASTEXITCODE
} finally {
    Pop-Location
}

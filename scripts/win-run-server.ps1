$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
& (Join-Path $PSScriptRoot "win-build.ps1") -IncludeTests:$false
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

Push-Location $Root
try {
    & java "-Dfile.encoding=UTF-8" -cp "out\main" com.cafeflow.server.CafeServerApp @args
    exit $LASTEXITCODE
} finally {
    Pop-Location
}

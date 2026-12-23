param([string]$Table = "")
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
& (Join-Path $PSScriptRoot "win-build.ps1") -IncludeTests:$false
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

Push-Location $Root
try {
    if ($Table) {
        & java "-Dfile.encoding=UTF-8" -cp "out\main" com.cafeflow.client.CafeCustomerApp "--table=$Table" @args
    } else {
        & java "-Dfile.encoding=UTF-8" -cp "out\main" com.cafeflow.client.CafeCustomerApp @args
    }
    exit $LASTEXITCODE
} finally {
    Pop-Location
}

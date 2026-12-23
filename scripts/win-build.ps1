param([switch]$IncludeTests = $true, [switch]$NoTests)
$ErrorActionPreference = "Stop"
if ($NoTests) { $IncludeTests = $false }

$Root = Split-Path -Parent $PSScriptRoot
Push-Location $Root
try {
    New-Item -ItemType Directory -Force -Path "out\main" | Out-Null

    $MainFiles = Get-ChildItem -Path "src" -Recurse -Filter "*.java" | ForEach-Object {
        Resolve-Path -Relative $_.FullName
    }
    if (-not $MainFiles) {
        throw "No Java source files found under src\"
    }

    $MainArgFile = "out\main-sources.txt"
    $Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllLines((Join-Path $Root $MainArgFile), ($MainFiles | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' }), $Utf8NoBom)

    & javac -encoding UTF-8 -d "out\main" "@$MainArgFile"
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }

    if ($IncludeTests -and (Test-Path "test")) {
        $TestFiles = Get-ChildItem -Path "test" -Recurse -Filter "*.java" | ForEach-Object {
            Resolve-Path -Relative $_.FullName
        }
        if ($TestFiles) {
            New-Item -ItemType Directory -Force -Path "out\test" | Out-Null
            $TestArgFile = "out\test-sources.txt"
            [System.IO.File]::WriteAllLines((Join-Path $Root $TestArgFile), ($TestFiles | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' }), $Utf8NoBom)

            & javac -encoding UTF-8 -cp "out\main" -d "out\test" "@$TestArgFile"
            if ($LASTEXITCODE -ne 0) {
                exit $LASTEXITCODE
            }
        }
    }

    Write-Host "Build succeeded." -ForegroundColor Green
} finally {
    Pop-Location
}

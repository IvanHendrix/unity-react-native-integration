param(
    [Parameter(Mandatory = $true)]
    [string]$ExportRoot
)

$ErrorActionPreference = "Stop"

function Resolve-UnityLibrarySource {
    param([string]$Root)

    $root = (Resolve-Path $Root).Path
    $nested = Join-Path $root "unityLibrary"
    if (Test-Path (Join-Path $nested "src\main")) {
        return $nested
    }
    if (Test-Path (Join-Path $root "src\main")) {
        return $root
    }
    throw "Could not find unityLibrary/src/main under '$root'"
}

function Copy-DirectorySafe {
    param(
        [string]$From,
        [string]$To
    )
    New-Item -ItemType Directory -Force -Path $To | Out-Null
    robocopy $From $To /E /NFL /NDL /NJH /NJS /NC /NS | Out-Null
    if ($LASTEXITCODE -ge 8) {
        throw "Robocopy failed from '$From' to '$To' (exit code: $LASTEXITCODE)"
    }
}

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$targetUnityLibrary = Join-Path $projectRoot "android\unityLibrary"
$sourceUnityLibrary = Resolve-UnityLibrarySource -Root $ExportRoot

$sourceSrcMain = Join-Path $sourceUnityLibrary "src\main"
$sourceLibs = Join-Path $sourceUnityLibrary "libs"
$targetSrcMain = Join-Path $targetUnityLibrary "src\main"
$targetLibs = Join-Path $targetUnityLibrary "libs"

Copy-DirectorySafe -From $sourceSrcMain -To $targetSrcMain
if (Test-Path $sourceLibs) {
    Copy-DirectorySafe -From $sourceLibs -To $targetLibs
}

Write-Host "Unity export synced."
Write-Host "Source: $sourceUnityLibrary"
Write-Host "Target: $targetUnityLibrary"
Write-Host "Note: build.gradle was NOT overwritten."

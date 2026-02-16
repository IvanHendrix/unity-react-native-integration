param(
    [switch]$CleanInstall,
    [switch]$ResetMetro
)

$ErrorActionPreference = "Stop"

function Get-SdkDirFromLocalProperties {
    param([string]$Path)

    if (-not (Test-Path $Path)) {
        return $null
    }

    $line = (Get-Content $Path | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1)
    if (-not $line) {
        return $null
    }

    $value = $line.Substring("sdk.dir=".Length)
    $value = $value -replace '\\:', ':'
    $value = $value -replace '\\\\', '\'
    return $value
}

function Resolve-SdkDir {
    param([string]$LocalPropsPath)

    $fromLocalProps = Get-SdkDirFromLocalProperties -Path $LocalPropsPath
    if ($fromLocalProps -and (Test-Path $fromLocalProps)) {
        return $fromLocalProps
    }

    $candidates = @(
        $env:ANDROID_SDK_ROOT,
        $env:ANDROID_HOME
    ) | Where-Object { -not [string]::IsNullOrWhiteSpace($_) -and (Test-Path $_) }

    if ($candidates.Count -gt 0) {
        return $candidates[0]
    }

    $adbCommand = Get-Command adb -ErrorAction SilentlyContinue
    if ($adbCommand -and $adbCommand.Source) {
        $sdkFromAdb = Split-Path (Split-Path $adbCommand.Source -Parent) -Parent
        if ($sdkFromAdb -and (Test-Path $sdkFromAdb)) {
            return $sdkFromAdb
        }
    }

    throw "Android SDK path was not resolved. Set android/local.properties sdk.dir or ANDROID_SDK_ROOT/ANDROID_HOME."
}

function Get-ConnectedDevices {
    param([string]$AdbPath)
    $output = & $AdbPath devices
    return $output | Select-String -Pattern '^\S+\s+device$'
}

function Is-PortListening {
    param([int]$Port)
    $result = netstat -ano | Select-String -Pattern "LISTENING\s+\d+$" | Select-String -Pattern ":$Port\s"
    return $null -ne $result
}

function Kill-PortListeners {
    param([int]$Port)
    $procIds =
        netstat -ano |
        Select-String -Pattern ":$Port\s" |
        ForEach-Object { ($_ -split '\s+')[-1] } |
        Where-Object { $_ -match '^[0-9]+$' -and $_ -ne '0' } |
        Select-Object -Unique

    foreach ($procId in $procIds) {
        try {
            taskkill /PID $procId /F | Out-Null
            Write-Host "Killed process on port ${Port}: PID=$procId"
        } catch {
            Write-Warning "Failed to kill PID=$procId on port $Port"
        }
    }
}

function Ensure-EmulatorRunning {
    param([string]$SdkDir, [string]$AdbPath)

    $devices = Get-ConnectedDevices -AdbPath $AdbPath
    $needsStart = $devices.Count -eq 0

    if ($needsStart) {
        $emulatorExe = Join-Path $SdkDir "emulator\emulator.exe"
        if (-not (Test-Path $emulatorExe)) {
            throw "No connected devices and emulator.exe was not found at: $emulatorExe"
        }

        $avds = & $emulatorExe -list-avds | Where-Object { -not [string]::IsNullOrWhiteSpace($_) }
        if ($avds.Count -eq 0) {
            throw "No AVDs found. Create one in Android Studio Device Manager."
        }

        $avd = [string]@($avds)[0]
        $avd = $avd.Trim()
        Write-Host "Starting emulator AVD: $avd"
        Start-Process -FilePath $emulatorExe -ArgumentList "-avd `"$avd`"" | Out-Null
    } else {
        Write-Host "ADB device detected."
    }

    & $AdbPath wait-for-device | Out-Null

    for ($i = 0; $i -lt 120; $i++) {
        $boot = (& $AdbPath shell getprop sys.boot_completed).Trim()
        $bootAnim = (& $AdbPath shell getprop init.svc.bootanim).Trim()
        $pm = (& $AdbPath shell pm path android 2>$null).Trim()

        if ($boot -eq "1" -and $bootAnim -eq "stopped" -and $pm.StartsWith("package:")) {
            Write-Host "Emulator fully ready."
            return
        }
        Start-Sleep -Seconds 2
    }

    throw "Emulator is not fully ready (boot completed / package manager) in time."
}

function Ensure-MetroRunning {
    param([string]$ProjectRoot)

    if (Is-PortListening -Port 8081) {
        Write-Host "Metro already listening on port 8081."
        return
    }

    Write-Host "Starting Metro in new PowerShell window..."
    Start-Process -FilePath powershell -ArgumentList @(
        "-NoProfile",
        "-ExecutionPolicy", "Bypass",
        "-Command", "cd `"$ProjectRoot`"; npm start -- --reset-cache"
    ) | Out-Null

    for ($i = 0; $i -lt 30; $i++) {
        if (Is-PortListening -Port 8081) {
            Write-Host "Metro is listening on 8081."
            return
        }
        Start-Sleep -Seconds 1
    }

    throw "Metro did not start on port 8081."
}

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$androidDir = Join-Path $projectRoot "android"
$localProps = Join-Path $androidDir "local.properties"
$sdkDir = Resolve-SdkDir -LocalPropsPath $localProps
$adb = Join-Path $sdkDir "platform-tools\adb.exe"

if (-not (Test-Path $adb)) {
    throw "adb not found at $adb"
}

Write-Host "Using adb: $adb"
& $adb start-server | Out-Null

if ($ResetMetro) {
    Kill-PortListeners -Port 8081
}

Ensure-EmulatorRunning -SdkDir $sdkDir -AdbPath $adb
Ensure-MetroRunning -ProjectRoot $projectRoot

if ($CleanInstall) {
    Write-Host "Uninstalling app for a clean install..."
    & $adb uninstall com.rnunitytest | Out-Null
}

& $adb reverse tcp:8081 tcp:8081 | Out-Null
Write-Host "adb reverse tcp:8081 tcp:8081"

Set-Location $projectRoot
npx react-native run-android --no-packager

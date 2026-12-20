# Compila la app del reloj y la instala por adb.
# Los datos llegan del teléfono por Wear Data Layer (misma firma y applicationId).
# Si hay varios relojes/dispositivos adb, indica el reloj con -Serial.
param(
    [string]$Serial = '',
    [switch]$Build
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$watchDir = Join-Path $root 'watch'
$apk = Join-Path $watchDir 'build\app\outputs\flutter-apk\app-release.apk'
$package = 'dev.claudecontrol.claude_usage'
$activity = "$package/.MainActivity"

function Get-WatchSerial([string]$Preferred) {
    if ($Preferred) { return $Preferred }
    $online = @(& adb devices -l | Select-Object -Skip 1 | Where-Object { $_ -match '\sdevice(\s|$)' })
    $watchOnly = foreach ($line in $online) {
        if ($line -match '^(.*?)\s+device\b' -and $line -match 'product:wise|model:SM_R') {
            $serial = $Matches[1]
            $tid = if ($line -match 'transport_id:(\d+)') { [int]$Matches[1] } else { 0 }
            [pscustomobject]@{ Serial = $serial; Transport = $tid }
        }
    }
    $list = @($watchOnly)
    if ($list.Count -eq 0) {
        throw 'No hay ningún reloj Wear OS conectado por adb. Activa la depuración inalámbrica en el reloj y empareja/conecta (adb pair / adb connect).'
    }
    return ($list | Sort-Object Transport -Descending | Select-Object -First 1).Serial
}

$Serial = Get-WatchSerial $Serial

if ($Build -or -not (Test-Path $apk)) {
    Write-Host 'Compilando APK del reloj (Flutter, solo ARM de 32 bits)…'
    Push-Location $watchDir
    try {
        & flutter build apk --release --target-platform android-arm
        if ($LASTEXITCODE -ne 0) { throw 'La compilación del reloj falló.' }
    } finally {
        Pop-Location
    }
}

& adb -s $Serial install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'adb install falló en el reloj.' }
& adb -s $Serial shell am force-stop $package
& adb -s $Serial shell am start -n $activity
Write-Host "App del reloj instalada y abierta ($Serial)."

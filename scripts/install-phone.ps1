# Compila la app compañera del teléfono y la instala por adb.
# La app del teléfono guarda y renueva la sesión de Claude y sincroniza el
# consumo con el reloj mediante Wear Data Layer.
param(
    [string]$Serial = '',
    [switch]$Build
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$phoneDir = Join-Path $root 'phone'
$apk = Join-Path $phoneDir 'app\build\outputs\apk\release\app-release.apk'
$activity = 'dev.claudecontrol.claude_usage/dev.claudecontrol.companion.MainActivity'

function Get-PhoneSerial([string]$Preferred) {
    if ($Preferred) { return $Preferred }
    $online = @(& adb devices -l | Select-Object -Skip 1 | Where-Object { $_ -match '\sdevice(\s|$)' })
    $candidates = foreach ($line in $online) {
        if ($line -match '^(.*?)\s+device\b') {
            $serial = $Matches[1]
            $tid = if ($line -match 'transport_id:(\d+)') { [int]$Matches[1] } else { 0 }
            # Excluye relojes Wear OS (product:wise*, model:SM-R*)
            if ($line -match 'product:wise|model:SM_R') { continue }
            [pscustomobject]@{ Serial = $serial; Transport = $tid }
        }
    }
    $list = @($candidates)
    if ($list.Count -eq 0) {
        throw 'No hay ningún teléfono conectado por adb. Activa Depuración USB o Depuración inalámbrica y conecta/empareja el teléfono.'
    }
    return ($list | Sort-Object Transport -Descending | Select-Object -First 1).Serial
}

$serial = Get-PhoneSerial $Serial
Write-Host "Teléfono detectado: $serial"

if ($Build -or -not (Test-Path $apk)) {
    Write-Host 'Compilando app del teléfono (Gradle)…'
    Push-Location $phoneDir
    try {
        & .\gradlew.bat assembleRelease --console=plain
        if ($LASTEXITCODE -ne 0) { throw 'La compilación de la app del teléfono falló.' }
    } finally {
        Pop-Location
    }
}

& adb -s $serial install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'adb install falló en el teléfono.' }
& adb -s $serial shell am force-stop dev.claudecontrol.claude_usage | Out-Null
& adb -s $serial shell am start -n $activity | Out-Null
Write-Host "App del teléfono instalada y abierta ($serial)."

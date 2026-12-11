param(
    [Parameter(Mandatory)][string]$Device,
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [switch]$SkipInstall
)

$ErrorActionPreference = 'Stop'
$package = 'com.cuytv.app'
$project = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$apk = Join-Path $project 'app/build/outputs/apk/debug/app-debug.apk'
$remoteXml = '/data/local/tmp/cuytv-smoke.xml'

function Invoke-Adb {
    & $Adb -s $Device @args
    if ($LASTEXITCODE -ne 0) { throw "ADB falló: $args" }
}

function Get-Screen {
    for ($attempt = 0; $attempt -lt 5; $attempt++) {
        Invoke-Adb shell rm -f $remoteXml
        Invoke-Adb shell uiautomator dump $remoteXml | Out-Null
        $dump = & $Adb -s $Device shell "if [ -r $remoteXml ]; then cat $remoteXml; fi"
        if ($dump) {
            [xml]$screen = $dump -join ''
            if ($screen.SelectSingleNode("//node[@package='$package']")) { return $screen }
        }
        Start-Sleep -Seconds 1
    }
    throw 'Cuy TV no llegó al primer plano en el emulador.'
}

function Find-Label($screen, [string]$Label) {
    $screen.SelectNodes('//node[@text]') | Where-Object { $_.text -eq $Label } |
        Select-Object -First 1
}

function Assert-Label($screen, [string]$Label) {
    if (-not (Find-Label $screen $Label)) { throw "Falta el texto en pantalla: $Label" }
}

function Tap-Label($screen, [string]$Label) {
    $element = Find-Label $screen $Label
    if (-not $element) { throw "No se pudo tocar: $Label" }
    if ($element.bounds -notmatch '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') { throw "Posición inválida: $Label" }
    Invoke-Adb shell input tap ([int](([int]$Matches[1] + [int]$Matches[3]) / 2)) ([int](([int]$Matches[2] + [int]$Matches[4]) / 2))
}

if (-not $SkipInstall) {
    Invoke-Adb install --no-streaming -r $apk | Out-Host
    Start-Sleep -Seconds 5
}
Invoke-Adb shell am start -S -W -n "$package/.MainActivity" | Out-Host
$start = Get-Screen
Tap-Label $start 'Ajustes'
$settings = Get-Screen
Assert-Label $settings 'Cuy TV 0.6.0'
if (Find-Label $settings 'Cortos de demostración') { throw 'Ajustes aún ofrece los cortos retirados.' }
Invoke-Adb shell input keyevent KEYCODE_BACK
Tap-Label (Get-Screen) 'Plugins'
Tap-Label (Get-Screen) 'Comunidad'
Tap-Label (Get-Screen) 'Buscar plugins'
Invoke-Adb shell input text Vampi
Invoke-Adb shell input keyevent KEYCODE_BACK
$results = Get-Screen
Assert-Label $results 'Televisión pública'
if (Find-Label $results 'Instalar') { Tap-Label $results 'Instalar' }
for ($attempt=0; $attempt -lt 5; $attempt++) {
    $results = Get-Screen
    if (Find-Label $results 'Abrir biblioteca') { break }
    Start-Sleep -Seconds 2
}
Tap-Label $results 'Abrir biblioteca'
$channels = Get-Screen
Assert-Label $channels 'Canal Institucional'
Assert-Label $channels 'Señal Colombia'
Write-Output 'Ajustes, búsqueda por alias, instalación y biblioteca verificadas.'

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
    Invoke-Adb install -r $apk | Out-Host
    Start-Sleep -Seconds 3
}
Invoke-Adb shell am start -S -W -n "$package/.MainActivity" | Out-Host
Tap-Label (Get-Screen) 'Ajustes'
Tap-Label (Get-Screen) 'Cortos de demostración'
Tap-Label (Get-Screen) 'Sintel'
$film = Get-Screen
$play = if (Find-Label $film '▶  Reanudar') { '▶  Reanudar' } else { '▶  Reproducir' }
Tap-Label $film $play
$player = Get-Screen
Assert-Label $player 'Fragmento de demostración'
if (Find-Label $player 'No se pudo reproducir el fragmento.') { throw 'El reproductor informó un error' }
Start-Sleep -Seconds 3
Tap-Label $player '‹  Volver'
$film = Get-Screen
Assert-Label $film '▶  Reanudar'
if (Find-Label $film 'Añadir a Mi lista') {
    Tap-Label $film 'Añadir a Mi lista'
    $film = Get-Screen
}
Assert-Label $film 'Quitar de Mi lista'
Tap-Label $film '‹  Volver'
Assert-Label (Get-Screen) 'Sintel'

Invoke-Adb shell am force-stop $package
Invoke-Adb shell am start -W -n "$package/.MainActivity" | Out-Host
Tap-Label (Get-Screen) 'Mi lista'
Assert-Label (Get-Screen) 'Sintel'
Tap-Label (Get-Screen) 'Sintel'
Assert-Label (Get-Screen) '▶  Reanudar'
Tap-Label (Get-Screen) '‹  Volver'
Tap-Label (Get-Screen) 'Buscar'
Tap-Label (Get-Screen) 'Título o género'
Start-Sleep -Seconds 2
foreach ($key in @('KEYCODE_B', 'KEYCODE_U', 'KEYCODE_C', 'KEYCODE_K')) {
    Invoke-Adb shell input keyevent $key
    Start-Sleep -Milliseconds 250
}
$search = Get-Screen
Assert-Label $search 'buck'
Assert-Label $search 'Big Buck Bunny'
if (Find-Label $search 'Sintel') { throw 'La búsqueda mostró un resultado que no coincidía' }

Write-Output 'Catálogo, reproducción, favoritos, persistencia tras reiniciar y búsqueda verificados.'

# Mantiene vivo el puente USB entre el celular y el servidor de la laptop (adb reverse).
# El puente se pierde cuando se reinicia adb o se mueve el cable; este script lo vuelve a crear cada 3 segundos.
# Uso: abre una terminal, ejecuta  .\scripts\mantener-puente.ps1  y déjala abierta mientras pruebas o presentas (Ctrl+C para parar).
param([int]$Puerto = 8080)

$raiz = Split-Path -Parent $PSScriptRoot
$sdk = $null
$local = Join-Path $raiz "local.properties"
if (Test-Path $local) {
    $linea = Get-Content $local | Where-Object { $_ -match "^sdk.dir=" } | Select-Object -First 1
    if ($linea) { $sdk = ($linea -replace "^sdk.dir=", "") -replace "\\\\", "\" -replace "\\:", ":" }
}
$adb = if ($sdk -and (Test-Path (Join-Path $sdk "platform-tools\adb.exe"))) { Join-Path $sdk "platform-tools\adb.exe" } else { "adb" }

Write-Host "Puente adb en el puerto $Puerto activo. Deja esta ventana abierta (Ctrl+C para parar)."
while ($true) {
    $lista = & $adb reverse --list 2>$null
    if (-not ($lista -match "tcp:$Puerto")) {
        & $adb reverse "tcp:$Puerto" "tcp:$Puerto" 2>$null | Out-Null
    }
    Start-Sleep -Seconds 3
}

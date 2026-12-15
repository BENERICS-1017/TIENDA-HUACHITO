$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path .env) { Write-Host '.env ya existe; se conserva para no perder acceso a los datos.'; exit }
function New-Secret { $b = New-Object byte[] 24; $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create(); $rng.GetBytes($b); $rng.Dispose(); return (($b | ForEach-Object { $_.ToString('x2') }) -join '') }
@("PUBLIC_URL=http://127.0.0.1:8088", "BIND_IP=127.0.0.1", "DB_ROOT_PASSWORD=$(New-Secret)", "DB_PASSWORD=$(New-Secret)", "KC_DB_PASSWORD=$(New-Secret)", "KC_ADMIN_USERNAME=storeadmin", "KC_ADMIN_PASSWORD=$(New-Secret)") | Set-Content -Encoding ascii .env
Write-Host 'Configuracion creada. Consulte KC_ADMIN_PASSWORD en .env de manera privada. Ejecute docker compose up -d --build.'

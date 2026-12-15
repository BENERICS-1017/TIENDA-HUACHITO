$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (!(Test-Path backups)) { New-Item -ItemType Directory backups | Out-Null }
$timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$name = 'tienda-' + $timestamp + '.sql'
# El volcado se realiza en el contenedor y se copia en modo binario, evitando cambios de codificacion de PowerShell.
docker compose exec -T mariadb sh -c 'mariadb-dump -uroot -p"$MARIADB_ROOT_PASSWORD" --single-transaction --databases store keycloak > /tmp/store-backup.sql'
if ($LASTEXITCODE -ne 0) { throw 'No se pudo generar el respaldo' }
docker compose cp mariadb:/tmp/store-backup.sql "backups/$name"
if ($LASTEXITCODE -ne 0) { throw 'No se pudo copiar el respaldo' }
docker compose exec -T mariadb rm -f /tmp/store-backup.sql
$images = "backups/product-images-$timestamp"
$imageState = docker compose exec -T backend sh -c 'if [ -d /data/product-images ]; then echo present; else echo absent; fi'
if ($LASTEXITCODE -ne 0) { throw 'No se pudo comprobar el directorio de imágenes' }
if ($imageState.Trim() -eq 'present') {
  docker compose cp backend:/data/product-images $images
  if ($LASTEXITCODE -ne 0) { throw 'No se pudieron copiar las imágenes de productos' }
  Write-Host "Respaldo local creado: backups/$name y $images. Copiar a medio externo cifrado y probar restauracion."
} else {
  Write-Host "Respaldo local creado: backups/$name. Aun no hay imágenes de productos para respaldar."
}

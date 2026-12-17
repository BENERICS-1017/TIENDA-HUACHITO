
$ErrorActionPreference = "Stop"

$proyecto = "C:\Users\BENERIC\Documents\Semestre 2026-ll 6to ciclo\Proyecto Final Desarrollo 2\SistemaTienda"

$checkout = $env:TEAMCITY_BUILD_CHECKOUTDIR

if (-not $checkout) {
    throw "No se encontro el checkout de TeamCity."
}

$compose = Join-Path $proyecto "docker-compose.yml"
$envFile = Join-Path $proyecto ".env"

if (-not (Test-Path $compose)) {
    throw "No existe docker-compose.yml"
}

if (-not (Test-Path $envFile)) {
    throw "No existe .env"
}

if (-not (Test-Path (Join-Path $checkout "apistore\Dockerfile"))) {
    throw "No existe el Dockerfile del backend en el checkout"
}

if (-not (Test-Path (Join-Path $checkout "appstore\Dockerfile"))) {
    throw "No existe el Dockerfile del frontend en el checkout"
}

$override = Join-Path $env:TEMP "huachito-teamcity-override.yml"
$ruta = $checkout.Replace("\", "/")

@"
services:
  backend:
    build:
      context: "$ruta/apistore"
  frontend:
    build:
      context: "$ruta/appstore"
"@ | Set-Content -Path $override -Encoding utf8

$dcArgs = @(
    "--project-directory", $proyecto,
    "--env-file", $envFile,
    "-p", "sistema-tienda",
    "-f", $compose,
    "-f", $override
)

try {
    Write-Host "=== Verificando configuracion ==="

    & docker compose @dcArgs config --quiet
    if ($LASTEXITCODE -ne 0) {
        throw "Configuracion Docker invalida"
    }

    Write-Host "=== Construyendo backend y frontend ==="

    & docker compose @dcArgs build backend frontend
    if ($LASTEXITCODE -ne 0) {
        throw "Error al construir imagenes"
    }

    Write-Host "=== Actualizando aplicacion ==="

    & docker compose @dcArgs up -d --no-build --no-deps backend frontend
    if ($LASTEXITCODE -ne 0) {
        throw "Error al actualizar los contenedores"
    }

    Write-Host "=== Comprobando frontend ==="

    $correcto = $false

    for ($i = 1; $i -le 15; $i++) {
        try {
            $respuesta = Invoke-WebRequest `
                -Uri "http://127.0.0.1:8088/" `
                -UseBasicParsing `
                -TimeoutSec 5

            if ($respuesta.StatusCode -eq 200) {
                $correcto = $true
                break
            }
        }
        catch {
            Start-Sleep -Seconds 2
        }
    }

    if (-not $correcto) {
        throw "El frontend no responde correctamente"
    }

    Write-Host "DESPLIEGUE HUACHITO COMPLETADO"
}
finally {
    Remove-Item $override -ErrorAction SilentlyContinue
}

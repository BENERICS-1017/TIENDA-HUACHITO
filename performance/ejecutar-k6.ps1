param(
    [ValidateSet(10,50,100,150,200,250)][int[]]$Vus = @(10,50,100,150,200,250),
    [string]$BaseUrl = $(if ($env:BASE_URL) { $env:BASE_URL } else { 'http://127.0.0.1:51876' })
)
$ErrorActionPreference = 'Stop'
if ($BaseUrl -cnotmatch '^http://127\.0\.0\.1:(5[0-9]{4})\z') { throw 'Solo loopback, puertos 50000-59999.' }
$port = $Matches[1]
$lab = [guid]::NewGuid().ToString('N')
$classes = Join-Path $env:TEMP "huachito-$lab"
$web = "$HOME\.m2\repository\org\springframework\spring-web\7.0.6\spring-web-7.0.6.jar"
if (!(Test-Path $web)) { throw 'Falta spring-web 7.0.6 en Maven local. Consulte RESULTADOS_K6.md.' }
Push-Location $PSScriptRoot
try {
    New-Item -ItemType Directory -Force resultados | Out-Null
    New-Item -ItemType Directory $classes | Out-Null
    javac -proc:none -cp $web -d $classes SaludAislada.java ../apistore/src/main/java/com/epiis/apistore/controller/GeneralController.java
    if ($LASTEXITCODE) { throw 'Fallo javac' }
    $server = Start-Process java -ArgumentList "-cp `"$classes`" SaludAislada $port $lab" -WindowStyle Hidden -PassThru
    $failed = $false
    foreach ($n in $Vus) {
        $ready = $false
        for ($i=0; $i -lt 30; $i++) {
            if ($server.HasExited) { throw 'Servidor aislado detenido o puerto ocupado' }
            try {
                $r = Invoke-WebRequest "$BaseUrl/api/health" -UseBasicParsing -MaximumRedirection 0 -TimeoutSec 2
                $ready = $r.StatusCode -eq 200 -and $r.Headers['X-Lab'] -eq $lab -and ($r.Content | ConvertFrom-Json).status -eq 'UP'
            } catch { $ready = $false }
            if ($ready) { break }
            Start-Sleep -Milliseconds 200
        }
        if (!$ready) { throw 'No se verifico el laboratorio; carga cancelada' }
        Write-Host "Laboratorio UP: $BaseUrl - $n VUs"
        k6 run --quiet --no-usage-report -e "BASE_URL=$BaseUrl" -e "VUS=$n" -e "LAB_ID=$lab" carga-250-usuarios.js
        $code = $LASTEXITCODE
        if ($code -notin 0,99) { throw "Error de k6: $code" }
        & ./actualizar-tabla.ps1
        if ($code -eq 99) { $failed = $true }
    }
    if ($failed) { throw 'Hay thresholds incumplidos' }
} finally {
    if ($server -and !$server.HasExited) { $server.Kill(); $server.WaitForExit() }
    Pop-Location
    if ((Split-Path $classes -Leaf) -eq "huachito-$lab" -and (Test-Path -LiteralPath $classes)) {
        Remove-Item -LiteralPath $classes -Recurse -Force
    }
}

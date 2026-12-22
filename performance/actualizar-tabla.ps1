$ErrorActionPreference = 'Stop'
$doc = Join-Path $PSScriptRoot 'RESULTADOS_K6.md'
$marker = '<!-- filas-k6 -->'
$parts = [IO.File]::ReadAllText($doc).Split([string[]]@($marker), [StringSplitOptions]::None)
if ($parts.Count -ne 3) { throw 'Se requieren dos marcadores de tabla' }
$rows = foreach ($file in Get-ChildItem "$PSScriptRoot/resultados" -Filter '*.json' -File | Sort-Object Name) {
    $r = Get-Content -Raw -LiteralPath $file.FullName | ConvertFrom-Json
    $rules = @($r.thresholds.psobject.Properties | ForEach-Object { $_.Value })
    if ($rules.Count -ne 4 -or $r.requests -lt 1) { throw "Resumen incompleto: $file" }
    $result = if ($rules -contains $false) { 'FALLA' } else { 'PASA' }
    $date = ([datetimeoffset]::Parse($r.end)).UtcDateTime.ToString('yyyy-MM-dd HH:mm:ss')
    $values = @($date,$r.scenario,$r.endpoint,$r.vus,($r.durationMs/1000),$r.requests,$r.rps,$r.avgMs,$r.p95Ms,($r.errorRate*100),($r.checkRate*100),$result)
    [string]::Format([cultureinfo]::InvariantCulture, '| {0} | {1} | {2} | {3} | {4:F2} | {5} | {6:F2} | {7:F3} | {8:F3} | {9:F4}% | {10:F4}% | {11} |', $values)
}
if (!$rows) { throw 'Sin resultados' }
$header = ($parts[1].Trim() -split '\r?\n')[0..1] -join "`n"
$content = $parts[0] + $marker + "`n`n" + $header + "`n" + ($rows -join "`n") + "`n`n" + $marker + $parts[2]
[IO.File]::WriteAllText($doc, $content, [Text.UTF8Encoding]::new($false))
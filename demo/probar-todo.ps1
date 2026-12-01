# Corre las pruebas unitarias de los cinco proyectos (Eureka, gateway y tres servicios) DENTRO de Docker (BKD-07), con el mismo Maven 3.9.16 y
# Java 21.0.12 de las imágenes: no hace falta tener Java ni Maven instalados. Usa la etapa "pruebas" de cada Dockerfile.
#   .\demo\probar-todo.ps1
$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot -Parent
$servicios = 'eureka-server', 'api-gateway', 'ms-usuarios', 'ms-contenido', 'ms-progreso'
$total = 0; $fallaron = @()
foreach ($ms in $servicios) {
    Write-Host "== $ms" -ForegroundColor Cyan
    # --no-cache-filter pruebas: las pruebas corren siempre, aunque el código no haya cambiado
    $log = & { $ErrorActionPreference = 'Continue'; docker build --target pruebas --no-cache-filter pruebas --progress plain (Join-Path $raiz $ms) 2>&1 | ForEach-Object { "$_" } }
    $ok = $LASTEXITCODE -eq 0
    $resumen = $log | Select-String 'Tests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+$' | Select-Object -Last 1
    if ($resumen) {
        Write-Host ("   " + ($resumen.Line -replace '^#\d+ [\d.]+ ', '' -replace '\[\w+\]\s*', '')) -ForegroundColor $(if ($ok) { 'Green' } else { 'Red' })
        $total += [int]([regex]::Match($resumen.Line, 'Tests run: (\d+)').Groups[1].Value)
    }
    if (-not $ok) {
        $fallaron += $ms
        $log | Select-String 'FAIL|ERROR' | Select-Object -First 15 | ForEach-Object { Write-Host "   $($_.Line)" -ForegroundColor Red }
    }
}
Write-Host ''
if ($fallaron) { Write-Host "Fallaron: $($fallaron -join ', ')" -ForegroundColor Red; exit 1 }
Write-Host "Todas las pruebas pasaron: $total en los cinco proyectos" -ForegroundColor Green

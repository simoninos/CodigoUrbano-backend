# Enciende MySQL y los cuatro servicios, cada uno en su propia ventana (así se ven sus logs en la defensa).
#   .\iniciar-todo.ps1
# Para apagar: cerrar las cuatro ventanas y, desde la raíz del backend, docker compose stop
$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot -Parent
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = 'C:\Program Files\Java\jdk-21' }

Write-Host '1/3 MySQL en Docker' -ForegroundColor Cyan
Push-Location $raiz
# Docker escribe su avance en stderr; en PowerShell 5.1 eso no es un error: se mira el código de salida
& { $ErrorActionPreference = 'Continue'; docker compose up -d 2>&1 | ForEach-Object { "   $_" } }
$codigo = $LASTEXITCODE
Pop-Location
if ($codigo -ne 0) { throw 'docker compose falló: ¿está abierto Docker Desktop?' }
do { Start-Sleep 2; $estado = docker inspect -f '{{.State.Health.Status}}' triskeledu-mysql } while ($estado -ne 'healthy')
Write-Host '   MySQL listo' -ForegroundColor Green

# Mientras ms-usuarios y ms-progreso no estén en el repositorio, se usan las copias de Para_companeros
function Find-Servicio([string]$nombre) {
    foreach ($ruta in (Join-Path $raiz $nombre), (Join-Path (Split-Path $raiz -Parent) "Para_companeros\$nombre")) {
        if (Test-Path (Join-Path $ruta 'pom.xml')) { return $ruta }
    }
    throw "No encuentro $nombre (ni en el backend ni en Para_companeros)"
}

Write-Host '2/3 Servicios (una ventana cada uno)' -ForegroundColor Cyan
$servicios = [ordered]@{ 'ms-usuarios' = 8081; 'ms-contenido' = 8082; 'ms-progreso' = 8083; 'api-gateway' = 8080 }
foreach ($ms in $servicios.Keys) {
    $ruta = Find-Servicio $ms
    $orden = "`$host.UI.RawUI.WindowTitle = '$ms :$($servicios[$ms])'; `$env:JAVA_HOME = '$env:JAVA_HOME'; Set-Location '$ruta'; .\mvnw.cmd spring-boot:run"
    Start-Process powershell -ArgumentList '-NoExit', '-Command', $orden
    Write-Host "   $ms desde $ruta"
}

Write-Host '3/3 Esperando que respondan (la primera vez Maven descarga dependencias y tarda más)' -ForegroundColor Cyan
foreach ($ms in $servicios.Keys) {
    $puerto = $servicios[$ms]
    for ($i = 0; $i -lt 150; $i++) {
        try { if ((Invoke-WebRequest -UseBasicParsing "http://localhost:$puerto/actuator/health").StatusCode -eq 200) { break } } catch { }
        Start-Sleep 2
    }
    if ($i -ge 150) { Write-Host "   $ms no respondió: revisa su ventana" -ForegroundColor Red } else { Write-Host "   $ms listo en :$puerto" -ForegroundColor Green }
}
Write-Host "`nTodo encendido. Siguiente: .\demo\demo-en-vivo.ps1" -ForegroundColor Green
# Enciende todo el backend en Docker: MySQL, Eureka, Kafka, ms-usuarios, ms-contenido, ms-progreso y el API Gateway.
#   .\iniciar-todo.ps1             construye las imágenes si cambió el código y enciende
#   .\iniciar-todo.ps1 -DesdeCero  además borra la base (vuelve a los datos de prueba)
# La app ya no pide la IP: en modo automático busca sola el gateway en la red (P01, "Servidor").
# Logs de un servicio: docker compose logs -f ms-progreso      Apagar: docker compose stop
param([switch]$DesdeCero)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot -Parent
Push-Location $raiz
try {
    # Docker escribe su avance en stderr; en PowerShell 5.1 eso no es un error: se mira el código de salida
    function Invoke-Compose([string[]]$argumentos) {
        & { $ErrorActionPreference = 'Continue'; docker compose @argumentos 2>&1 | ForEach-Object { "   $_" } }
        if ($LASTEXITCODE -ne 0) { throw "docker compose $($argumentos -join ' ') falló: ¿está abierto Docker Desktop?" }
    }

    if ($DesdeCero) {
        Write-Host 'Borrando la base (docker compose down -v)' -ForegroundColor Yellow
        Invoke-Compose @('down', '-v')
    }

    Write-Host '1/2 Construyendo y encendiendo los contenedores (la primera vez tarda varios minutos)' -ForegroundColor Cyan
    Invoke-Compose @('up', '-d', '--build')

    Write-Host '2/2 Esperando que respondan' -ForegroundColor Cyan
    $contenedores = 'triskeledu-mysql', 'triskeledu-eureka', 'triskeledu-kafka', 'triskeledu-ms-usuarios', 'triskeledu-ms-contenido', 'triskeledu-ms-progreso', 'triskeledu-gateway'
    foreach ($c in $contenedores) {
        for ($i = 0; $i -lt 90; $i++) {
            $estado = docker inspect -f '{{.State.Health.Status}}' $c 2>$null
            if ($estado -eq 'healthy') { break }
            Start-Sleep 2
        }
        if ($estado -eq 'healthy') { Write-Host "   $c listo" -ForegroundColor Green }
        else { Write-Host "   $c no respondió: docker compose logs $($c -replace 'triskeledu-','' -replace '^gateway$','api-gateway' -replace '^eureka$','eureka-server')" -ForegroundColor Red }
    }
} finally { Pop-Location }

# BKD-08: la app encuentra el gateway sola (Servidor: Local apagado). Las IP quedan solo como referencia
Write-Host "`nEureka (servicios registrados): http://localhost:8761" -ForegroundColor Cyan
Write-Host "`nDirecciones de este computador (la app las busca sola; solo como referencia):" -ForegroundColor Cyan
Get-NetIPAddress -AddressFamily IPv4 |
    Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' -and $_.InterfaceAlias -notmatch 'vEthernet|WSL|Loopback' } |
    ForEach-Object { Write-Host ("   {0,-16} {1}" -f $_.IPAddress, $_.InterfaceAlias) }
Write-Host "   (en el emulador basta con Servidor: Local)"
# Para que el teléfono llegue por Wi-Fi o por su punto de acceso, el firewall debe dejar entrar al gateway
if (-not (Get-NetFirewallRule -DisplayName 'CodigoUrbano gateway' -ErrorAction SilentlyContinue)) {
    Write-Host "`nFalta preparar el firewall para el teléfono (una sola vez): .\demo\preparar-red.ps1" -ForegroundColor Yellow
}
Write-Host "`nTodo encendido. Siguiente: .\demo\demo-en-vivo.ps1" -ForegroundColor Green

# Prepara Windows para que el teléfono llegue al gateway por Wi-Fi o por el punto de acceso del celular
# (la app lo busca sola en la red: Servidor con Local apagado). Se ejecuta una vez por computador, y de nuevo
# solo si en otra red la app no encuentra el servidor:
#   .\demo\preparar-red.ps1
# Pide permisos de administrador (el firewall los exige) y hace tres cosas:
#   1. Regla de entrada para el puerto del gateway en todos los perfiles de red (Privada, Pública y Dominio).
#   2. Desactiva las reglas que bloquean a Docker Desktop: en Windows un bloqueo gana sobre cualquier permiso.
#   3. Marca como Privadas las redes conectadas que están como Públicas (una red nueva queda Pública).
# Para deshacer la regla:  Remove-NetFirewallRule -DisplayName "CodigoUrbano gateway"
param([int]$Puerto = 0)
$ErrorActionPreference = 'Stop'

$identidad = [Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()
if (-not $identidad.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    Write-Host 'Pidiendo permisos de administrador...' -ForegroundColor Cyan
    $argumentos = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "`"$PSCommandPath`"")
    if ($Puerto -gt 0) { $argumentos += @('-Puerto', "$Puerto") }
    Start-Process powershell -Verb RunAs -ArgumentList $argumentos -Wait
    exit
}

try {
    # el puerto que publica docker-compose.yml para el gateway ("0.0.0.0:8090:8090" o "0.0.0.0:8080:8080")
    if ($Puerto -le 0) {
        $compose = Join-Path (Split-Path $PSScriptRoot -Parent) 'docker-compose.yml'
        $linea = Select-String -Path $compose -Pattern '"0\.0\.0\.0:(\d+):\d+"' | Select-Object -First 1
        $Puerto = if ($linea) { [int]$linea.Matches[0].Groups[1].Value } else { 8090 }
    }
    Write-Host "Puerto del gateway: $Puerto" -ForegroundColor Cyan

    # 1. regla de entrada para el puerto, en todos los perfiles
    $nombre = 'CodigoUrbano gateway'
    Get-NetFirewallRule -DisplayName $nombre -ErrorAction SilentlyContinue | Remove-NetFirewallRule
    New-NetFirewallRule -DisplayName $nombre -Direction Inbound -Protocol TCP -LocalPort $Puerto -Action Allow -Profile Any | Out-Null
    Write-Host "   Regla '$nombre' creada (TCP $Puerto, todos los perfiles)" -ForegroundColor Green

    # 2. reglas que bloquean a Docker Desktop
    $bloqueos = @(Get-NetFirewallRule -Action Block -Enabled True -ErrorAction SilentlyContinue |
        Where-Object { $_.DisplayName -match 'docker' })
    if ($bloqueos.Count -gt 0) {
        $bloqueos | Disable-NetFirewallRule
        $bloqueos | ForEach-Object { Write-Host "   Bloqueo desactivado: $($_.DisplayName) ($($_.Profile))" -ForegroundColor Green }
    } else {
        Write-Host '   Sin reglas que bloqueen a Docker' -ForegroundColor Green
    }

    # 3. redes conectadas como Públicas -> Privadas
    $publicas = @(Get-NetConnectionProfile | Where-Object { $_.NetworkCategory -eq 'Public' })
    foreach ($red in $publicas) {
        Set-NetConnectionProfile -InterfaceIndex $red.InterfaceIndex -NetworkCategory Private
        Write-Host "   Red '$($red.Name)' ($($red.InterfaceAlias)) ahora es Privada" -ForegroundColor Green
    }
    if ($publicas.Count -eq 0) { Write-Host '   Ninguna red conectada estaba como Pública' -ForegroundColor Green }

    # direcciones de este computador, como referencia: la app las busca sola
    Write-Host "`nDirecciones de este computador (la app las encuentra sola):" -ForegroundColor Cyan
    Get-NetIPAddress -AddressFamily IPv4 |
        Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' -and $_.InterfaceAlias -notmatch 'vEthernet|WSL|Loopback' } |
        ForEach-Object { Write-Host ("   {0,-16} {1}" -f $_.IPAddress, $_.InterfaceAlias) }
    Write-Host "`nListo. En la app: Servidor -> Local apagado -> Buscar de nuevo." -ForegroundColor Green
    Write-Host "Si sigue sin encontrarlo, revisa si un antivirus (Avast, McAfee, Kaspersky, Norton) tiene su propio firewall." -ForegroundColor Yellow
} catch {
    Write-Host "Error: $($_.Exception.Message)" -ForegroundColor Red
}
Read-Host "`nPresiona Enter para cerrar"

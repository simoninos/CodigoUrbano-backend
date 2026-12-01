# Demostración en vivo del backend (BKD-01 a BKD-07). Todo pasa por el API Gateway (puerto 8090).
# Requisito: el backend encendido en Docker (.\demo\iniciar-todo.ps1).
#   .\demo-en-vivo.ps1             pausa entre pasos (para la defensa)
#   .\demo-en-vivo.ps1 -SinPausa   corre todo seguido (para comprobar)
param([switch]$SinPausa, [string]$Gateway = 'http://localhost:8090')

$ErrorActionPreference = 'Stop'
$script:ok = 0; $script:fallas = 0
$LA_MONEDA = '4e2a401d-572c-52e2-a9d5-bb847e2fedf5'
$SACRAMENTINOS = 'd1d0bc0a-7b9b-55f0-80a6-bd11aa9d6fb9'

function Write-Paso([string]$titulo) {
    if (-not $SinPausa) { Read-Host "`n[Enter] siguiente paso" | Out-Null }
    Write-Host "`n=== $titulo" -ForegroundColor Cyan
}

# Envía la petición, muestra el código y un extracto de la respuesta, y compara con el código esperado
function Invoke-Api([string]$metodo, [string]$ruta, $cuerpo = $null, [string]$token = $null, [int]$esperado = 200) {
    $cab = @{}
    if ($token) { $cab['Authorization'] = "Bearer $token" }
    $p = @{ Uri = "$Gateway$ruta"; Method = $metodo; Headers = $cab; UseBasicParsing = $true }
    if ($null -ne $cuerpo) {
        $p['Body'] = [Text.Encoding]::UTF8.GetBytes((ConvertTo-Json -InputObject $cuerpo -Depth 6 -Compress))
        $p['ContentType'] = 'application/json; charset=utf-8'
    }
    try {
        $r = Invoke-WebRequest @p
        $codigo = [int]$r.StatusCode
        $texto = [Text.Encoding]::UTF8.GetString($r.RawContentStream.ToArray())
    } catch [Net.WebException] {
        $resp = $_.Exception.Response
        if ($null -eq $resp) { throw }
        $codigo = [int]$resp.StatusCode
        $texto = (New-Object IO.StreamReader($resp.GetResponseStream(), [Text.Encoding]::UTF8)).ReadToEnd()
    }
    $bien = $codigo -eq $esperado
    if ($bien) { $script:ok++ } else { $script:fallas++ }
    $color = if ($bien) { 'Green' } else { 'Red' }
    Write-Host ("{0} {1} -> {2}" -f $metodo, $ruta, $codigo) -ForegroundColor $color -NoNewline
    if (-not $bien) { Write-Host "  (se esperaba $esperado)" -ForegroundColor Red -NoNewline }
    Write-Host ''
    $corto = if ($texto.Length -gt 400) { $texto.Substring(0, 400) + ' ...' } else { $texto }
    if ($corto) { Write-Host "   $corto" -ForegroundColor DarkGray }
    if ($texto) { try { return $texto | ConvertFrom-Json } catch { return $null } }
}

# El token es texto en Base64: se puede leer lo que trae (no modificarlo, porque la firma dejaría de calzar)
function Show-Token([string]$token) {
    $carga = $token.Split('.')[1].Replace('-', '+').Replace('_', '/')
    $carga += '=' * ((4 - $carga.Length % 4) % 4)
    $json = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($carga)) | ConvertFrom-Json
    $vence = [DateTimeOffset]::FromUnixTimeSeconds([long]$json.exp).ToLocalTime().ToString('yyyy-MM-dd HH:mm')
    Write-Host "   token -> sub=$($json.sub)  rol=$($json.rol)  vence=$vence" -ForegroundColor Yellow
}

$sufijo = Get-Random -Minimum 1000 -Maximum 9999

Write-Paso '1. Los cuatro servicios están encendidos (a través del gateway)'
Invoke-Api GET '/actuator/health' | Out-Null

Write-Paso '2. Sin token no se entra (BKD-05): 401'
Invoke-Api GET '/api/puntos' -esperado 401 | Out-Null

Write-Paso '3. Contraseña incorrecta: 401 con el mismo mensaje que si el correo no existiera (RN-19)'
Invoke-Api POST '/api/auth/login' @{ correo = 'camila.explora@ejemplo.cl'; clave = 'Equivocada1' } -esperado 401 | Out-Null

Write-Paso '4. Registro de una cuenta nueva: ms-usuarios guarda la contraseña cifrada (BCrypt) y firma un token'
$nombre = "demo_$sufijo"
$reg = Invoke-Api POST '/api/auth/registro' @{ username = $nombre; correo = "$nombre@ejemplo.cl"; clave = 'Demo1234'; aceptaTerminos = $true } -esperado 201
$tNuevo = $reg.token; Show-Token $tNuevo

Write-Paso '5. El mismo correo otra vez: 409 y el mensaje bajo el campo'
Invoke-Api POST '/api/auth/registro' @{ username = "otro_$sufijo"; correo = "$nombre@ejemplo.cl"; clave = 'Demo1234'; aceptaTerminos = $true } -esperado 409 | Out-Null

Write-Paso '6. Datos inválidos: 400 con un mensaje por campo (RN-18)'
Invoke-Api POST '/api/auth/registro' @{ username = 'a'; correo = 'no-es-correo'; clave = '123'; aceptaTerminos = $false } -esperado 400 | Out-Null

Write-Paso '7. Con token, la cliente ve solo los puntos activos (ms-contenido, RN-15)'
$puntos = Invoke-Api GET '/api/puntos' -token $tNuevo
Write-Host "   $(@($puntos).Count) puntos visibles para un cliente" -ForegroundColor Yellow

Write-Paso '8. Un cliente no puede crear puntos: 403 (el rol se verifica en el servidor)'
$punto = @{ nombre = "Punto demo $sufijo"; descripcion = 'Creado en la demostración'; tipo = 'AIPC'; latitud = -33.4378; longitud = -70.6505; altitud = 560;
           imagenUri = 'android.resource://com.cookingplastic.triskeledu/drawable/punto_placeholder' }
Invoke-Api POST '/api/puntos' $punto -token $tNuevo -esperado 403 | Out-Null

Write-Paso '9. El administrador sí puede: 201 y el código QR se genera solo'
$tAdmin = (Invoke-Api POST '/api/auth/login' @{ correo = 'admin@ejemplo.cl'; clave = 'Demo1234' }).token
Show-Token $tAdmin
$nuevo = Invoke-Api POST '/api/puntos' $punto -token $tAdmin -esperado 201

Write-Paso '10. Escaneos hechos sin conexión, sincronizados en lote (ESC-02, EXC-08)'
Write-Host '   ms-progreso le pide la ubicación del punto a ms-contenido y revisa los 100 m' -ForegroundColor Yellow
$ahora = [DateTimeOffset]::Now.ToUnixTimeMilliseconds()
# SEG-03: el QR impreso lleva la firma del servidor; solo el administrador y el creador lo reciben firmado
$qrMoneda = (Invoke-Api GET "/api/puntos/$LA_MONEDA" -token $tAdmin).codigoQr
Write-Host "   QR firmado de La Moneda: $qrMoneda" -ForegroundColor Yellow
$lote = @(
    @{ id = [guid]::NewGuid().ToString(); puntoId = $LA_MONEDA; escaneadoEn = $ahora - 60000; latitud = -33.44300; longitud = -70.65388; altitud = 537; capsulaVistaEn = $ahora - 30000; codigoQr = $qrMoneda; precision = 6.5 },
    @{ id = [guid]::NewGuid().ToString(); puntoId = $LA_MONEDA; escaneadoEn = $ahora - 1000; latitud = -33.44300; longitud = -70.65388; altitud = 537; codigoQr = $qrMoneda },
    @{ id = [guid]::NewGuid().ToString(); puntoId = $SACRAMENTINOS; escaneadoEn = $ahora; latitud = -33.4378; longitud = -70.6505; altitud = 560 },
    @{ id = [guid]::NewGuid().ToString(); puntoId = 'no-existe'; escaneadoEn = $ahora; latitud = -33.4; longitud = -70.6; altitud = 0 },
    @{ id = [guid]::NewGuid().ToString(); puntoId = $SACRAMENTINOS; escaneadoEn = $ahora + 1000; latitud = -33.451344; longitud = -70.649306; altitud = 555; codigoQr = 'TRISKEL-PI-009.firmaInventada'; precision = 8 }
)
$r = Invoke-Api POST '/api/escaneos/sincronizar' $lote -token $tNuevo
$obtenido = ($r | ForEach-Object { if ($_.aceptado) { 'ACEPTADO' } else { $_.motivo } }) -join ' | '
$esperadoLote = 'ACEPTADO | DUPLICADO | LEJOS | LUGAR_DESCONOCIDO | QR_INVALIDO'
if ($obtenido -eq $esperadoLote) { $script:ok++ } else { $script:fallas++ }
Write-Host "   La Moneda a 7 m: aceptado | La Moneda otra vez: duplicado | Sacramentinos a 1,5 km: lejos | punto borrado | en Sacramentinos con la firma inventada: QR inválido" -ForegroundColor Yellow
Write-Host "   resultado: $obtenido" -ForegroundColor $(if ($obtenido -eq $esperadoLote) { 'Green' } else { 'Red' })

Write-Paso '11. Los puntos los calcula el servidor: escaneo 10 + cápsula 50 = 60'
$mio = Invoke-Api GET '/api/progreso/yo' -token $tNuevo
Write-Host "   puntos totales: $(($mio | Measure-Object puntosTotales -Sum).Sum)" -ForegroundColor Yellow

Write-Paso '12. Ranking: ms-progreso pide los nombres a ms-usuarios (LUG-06)'
$rk = Invoke-Api GET '/api/ranking?periodo=SIEMPRE' -token $tNuevo
$rk.filas | Select-Object -First 5 | ForEach-Object { Write-Host ("   {0}. {1,-20} {2} pts" -f $_.posicion, $_.username, $_.puntos) -ForegroundColor Yellow }
Write-Host ("   mi posición: {0}. {1} ({2} pts)" -f $rk.miPosicion.posicion, $rk.miPosicion.username, $rk.miPosicion.puntos) -ForegroundColor Yellow

Write-Paso '13. Comentario: se guarda y se lista con el nombre de quien lo escribió (ACT-04)'
Invoke-Api POST '/api/comentarios/sincronizar' @(@{ id = [guid]::NewGuid().ToString(); puntoId = $LA_MONEDA; texto = "Visita de la demostración $sufijo"; creadoEn = $ahora }) -token $tNuevo | Out-Null
$com = Invoke-Api GET "/api/comentarios?puntoId=$LA_MONEDA" -token $tNuevo
Write-Host "   más reciente: $($com[0].username): $($com[0].texto)" -ForegroundColor Yellow

Write-Paso '14. No se puede eliminar un punto con escaneos: ms-contenido le pregunta a ms-progreso (RN-30) -> 409'
Invoke-Api DELETE "/api/puntos/$LA_MONEDA" -token $tAdmin -esperado 409 | Out-Null

Write-Paso '15. El punto nuevo no tiene escaneos: se elimina (204)'
Invoke-Api DELETE "/api/puntos/$($nuevo.id)" -token $tAdmin -esperado 204 | Out-Null

Write-Host "`n=== Resultado: $($script:ok) correctos, $($script:fallas) con otro código" -ForegroundColor $(if ($script:fallas) { 'Red' } else { 'Green' })
Write-Host "Para ver los datos en MySQL: docker exec -it triskeledu-mysql mysql -utriskeledu -ptriskeledu"
if ($script:fallas) { exit 1 }
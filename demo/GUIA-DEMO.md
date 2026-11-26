# Cómo probar el backend y mostrarlo en vivo

Todo se ejecuta desde la raíz del backend, en PowerShell.

## Antes (una vez)

- **Docker Desktop** abierto (la ballena quieta en la barra de tareas).
- **Nada más.** No hace falta Java ni Maven en el computador: todo se compila, se prueba y se ejecuta dentro de Docker,
  con versiones fijas (Maven 3.9.16, Java 21.0.12, MySQL 8.4.9), iguales en cualquier equipo.
- Si PowerShell no deja ejecutar scripts: `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` (una sola vez).
- Ensaya la demo completa al menos una vez antes de la defensa: la primera vez Maven descarga dependencias y tarda
  varios minutos (construye las imágenes); las siguientes, menos de un minuto.

## 1. Pruebas automáticas (BKD-07)

Dentro de Docker, con el mismo Maven y Java de las imágenes (base H2 en memoria, no necesita MySQL encendido):

```
.\demo\probar-todo.ps1
```

Termina con "Todas las pruebas pasaron: 104 en los cuatro servicios". Si se tiene el JDK 21 instalado, también
sirve `.\mvnw.cmd test` en cada carpeta.

| Servicio | Pruebas |
| --- | --- |
| api-gateway | 3 |
| ms-usuarios | 22 |
| ms-contenido | 29 |
| ms-progreso | 24 |

## 2. Encender todo (Docker)

```
.\demo\iniciar-todo.ps1
```

Levanta **los cinco contenedores**: MySQL, `ms-usuarios`, `ms-contenido`, `ms-progreso` y `api-gateway`.
La primera vez construye las imágenes (Maven con Java 21 compila cada servicio dentro de Docker) y tarda varios minutos.
Termina cuando los cinco están sanos y muestra **las IP de este computador**.

Para partir con la base limpia (solo los datos de prueba): `.\demo\iniciar-todo.ps1 -DesdeCero`.

Ver qué pasa en un servicio durante la demo (una ventana por servicio):

```
docker compose logs -f ms-progreso
```

## 2b. El celular como punto de acceso (la app en un teléfono real)

1. En el celular, activa el **punto de acceso** (zona Wi-Fi portátil).
2. Conecta el computador a esa red Wi-Fi.
3. Ejecuta `.\demo\iniciar-todo.ps1` (o, si ya estaba encendido, `ipconfig`). Anota la IP del adaptador **Wi-Fi**,
   por ejemplo `192.168.43.10` o `10.x.x.x`. El celular la asigna, así que puede cambiar cada vez.
4. En la app, en **Iniciar sesión**, toca **"Servidor: …"** (abajo), escribe esa IP y toca **Guardar y probar**.
   Debe decir **"Guardado. El servidor responde"**. Sin puerto se usa el 8080.
5. Inicia sesión normalmente. **Sin el servidor no se puede iniciar sesión**: la app dice "Necesitas conexión para
   iniciar sesión". Si la conexión se pierde con la sesión abierta, aparece arriba la barra **"Sin conexión"**: se puede
   seguir escaneando, pero no comentar ni editar.
6. Los QR de los lugares se **descargan de nuevo** desde la edición del punto (administrador): ahora traen la firma
   del servidor (`TRISKEL-PI-001.xxxxxxxxxxxxxxxx`) y uno impreso antes, sin firma, se rechaza al sincronizar
   (`QR_INVALIDO`).

Si dice "no responde":
- El computador tiene que estar conectado a la red del celular, no a otra Wi-Fi.
- En el navegador del celular abre `http://IP:8080/actuator/health`; debe mostrar `{"status":"UP"}`.
- El firewall de Windows ya deja entrar a Docker Desktop. Si aun así no responde, en PowerShell **como administrador**:
  `New-NetFirewallRule -DisplayName "Triskeledu gateway 8080" -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow`

Solo el gateway (8080) queda abierto hacia la red: los microservicios y MySQL no son accesibles desde el celular.

## 3. La demostración

```
.\demo\demo-en-vivo.ps1
```

Avanza con **Enter**. Cada paso muestra la petición, el código HTTP (verde si es el esperado) y la respuesta.
Al final dice cuántos pasos dieron lo esperado: deben ser **18 correctos, 0 con otro código**.

| Paso | Qué se ve | Qué explicar |
| --- | --- | --- |
| 1 | `health` → 200 | La app solo conoce el gateway (8080); el gateway reenvía cada ruta a su servicio |
| 2 | Sin token → 401 | Ningún dato sale sin un token válido (BKD-05) |
| 3 | Clave mala → 401 | Mismo mensaje si falla el correo o la clave: no revela qué cuentas existen (RN-19) |
| 4 | Registro → 201 y token | ms-usuarios guarda la clave con BCrypt y **firma** el token (HS256). Se muestra qué trae: id, rol y vencimiento |
| 5 | Correo repetido → 409 | El mensaje viene con el campo, para mostrarlo bajo el campo en la app |
| 6 | Datos malos → 400 | Un mensaje por campo, los mismos textos que la app (RN-18) |
| 7 | 14 puntos | El cliente ve solo los activos; el administrador vería los 16 (RN-15) |
| 8 | Cliente crea punto → 403 | El rol lo revisa el **servidor**, no la app |
| 9 | Admin crea punto → 201 | El código QR se genera solo (`TRISKEL-PI-017`); el punto nace sin cápsula, inactivo |
| 10 | Lote de 5 escaneos | El administrador pide el **QR firmado** de La Moneda. ms-progreso **le pide a ms-contenido** la ubicación y el QR de cada punto: aceptado, duplicado, lejos, lugar desconocido y, en Sacramentinos con una firma inventada, QR inválido (EXC-08, SEG-03) |
| 11 | 60 puntos | Los calcula el servidor (10 + 50); no se aceptan los que mande el teléfono |
| 12 | Ranking | ms-progreso **le pide a ms-usuarios** los nombres; el usuario aparece en su posición aunque no esté arriba |
| 13 | Comentario | Se guarda y se lista con el nombre de quien lo escribió |
| 14 | Borrar La Moneda → 409 | ms-contenido **le pregunta a ms-progreso** si tiene escaneos antes de borrar (RN-30) |
| 15 | Borrar el punto nuevo → 204 | Sin escaneos, sí se puede |

Los pasos 10, 12 y 14 son los que muestran que son **microservicios que se comunican**, cada uno con su base.

Se puede repetir las veces que quieras: cada vez crea una cuenta nueva (`demo_NNNN`) y borra el punto que crea.

## 4. Los datos están en MySQL

```
docker exec -it triskeledu-mysql mysql -utriskeledu -ptriskeledu
```

```sql
SHOW DATABASES;   -- una base por servicio
SELECT username, rol, clave_hash FROM triskeledu_usuarios.usuarios ORDER BY creado_en DESC LIMIT 3;
SELECT usuario_id, punto_id, puntos_escaneo, puntos_capsula FROM triskeledu_progreso.progreso_puntos ORDER BY escaneado_en DESC LIMIT 3;
SELECT nombre, codigo_qr, activo FROM triskeledu_contenido.puntos_interes;
exit
```

Lo que conviene mostrar: la clave guardada empieza con `$2a$10$`. Es un hash BCrypt, no la contraseña.

## 5. Qué pasa si un servicio se cae (EXC-06)

1. Apaga **ms-progreso**: `docker compose stop ms-progreso`
2. Pide el ranking:
   ```
   $t = (Invoke-RestMethod -Method Post http://localhost:8080/api/auth/login -ContentType 'application/json' -Body '{"correo":"admin@ejemplo.cl","clave":"Demo1234"}').token
   curl.exe -i http://localhost:8080/api/ranking -H "Authorization: Bearer $t"
   ```
   → **503** `"El servicio no está disponible; intenta más tarde"`. El gateway responde por el servicio caído.
3. Borrar un punto también da **503**: ms-contenido no borra si no puede comprobar los escaneos.
4. Los demás siguen funcionando: `curl.exe http://localhost:8080/api/puntos -H "Authorization: Bearer $t"` → 200.
5. En la app: el ranking se muestra con lo que hay en el teléfono, y la sincronización queda pendiente hasta que vuelva.
6. Vuelve a encenderlo: `docker compose start ms-progreso` (en unos 20 segundos responde de nuevo).

## 6. Apagar

```
docker compose stop      # conserva los datos
docker compose down -v   # borra la base; la próxima vez parte con los datos de prueba
```

## Si algo falla

| Síntoma | Solución |
| --- | --- |
| `docker compose falló` | Abre Docker Desktop y espera a que diga "running" |
| `port is already allocated` (8080 o 3306) | Hay otro programa usando el puerto: ciérralo (por ejemplo, un servicio iniciado con `mvnw spring-boot:run`) |
| Un contenedor no queda `healthy` | Mira su log: `docker compose logs ms-usuarios` |
| La app en el celular no conecta | Sección 2b |
| El paso 10 no da `LEJOS` o `QR_INVALIDO` | La base tiene datos viejos de otra versión: `docker compose down -v` y enciende de nuevo |

## Usuarios de prueba

Contraseña `Demo1234` para todos: `camila.explora@ejemplo.cl` (cliente), `contenido@ejemplo.cl` (creador),
`admin@ejemplo.cl` (administrador) y `pendiente.demo@ejemplo.cl` (cuenta en revisión).

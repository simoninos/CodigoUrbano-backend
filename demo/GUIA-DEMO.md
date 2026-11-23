# Cómo probar el backend y mostrarlo en vivo

Todo se ejecuta desde la raíz del backend, en PowerShell.

## Antes (una vez)

- **Docker Desktop** abierto (la ballena quieta en la barra de tareas).
- **JDK 21** instalado. Si `JAVA_HOME` no está definido, los scripts usan `C:\Program Files\Java\jdk-21`.
- Si PowerShell no deja ejecutar scripts: `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` (una sola vez).
- Ensaya la demo completa al menos una vez antes de la defensa: la primera vez Maven descarga dependencias y tarda
  varios minutos; las siguientes, menos de un minuto.

## 1. Pruebas automáticas (BKD-07)

Sin Docker. En cada carpeta (`api-gateway`, `ms-usuarios`, `ms-contenido`, `ms-progreso`):

```
.\mvnw.cmd test
```

| Servicio | Pruebas |
| --- | --- |
| api-gateway | 3 |
| ms-usuarios | 22 |
| ms-contenido | 29 |
| ms-progreso | 24 |

## 2. Encender todo

```
.\demo\iniciar-todo.ps1
```

Levanta MySQL en Docker y abre **una ventana por servicio**, con su log. Termina cuando los cuatro responden.
Deja las ventanas a la vista: durante la demo se ve en cada una qué servicio atiende cada petición.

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
| 10 | Lote de 4 escaneos | ms-progreso **le pide a ms-contenido** la ubicación de cada punto y revisa los 100 m: aceptado, duplicado, lejos y lugar desconocido (EXC-08) |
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

1. Cierra la ventana de **ms-progreso**.
2. Pide el ranking:
   ```
   $t = (Invoke-RestMethod -Method Post http://localhost:8080/api/auth/login -ContentType 'application/json' -Body '{"correo":"admin@ejemplo.cl","clave":"Demo1234"}').token
   curl.exe -i http://localhost:8080/api/ranking -H "Authorization: Bearer $t"
   ```
   → **503** `"El servicio no está disponible; intenta más tarde"`. El gateway responde por el servicio caído.
3. Borrar un punto también da **503**: ms-contenido no borra si no puede comprobar los escaneos.
4. Los demás siguen funcionando: `curl.exe http://localhost:8080/api/puntos -H "Authorization: Bearer $t"` → 200.
5. Vuelve a encenderlo: en la carpeta de ms-progreso, `.\mvnw.cmd spring-boot:run`.

## 6. Apagar

Cierra las cuatro ventanas y luego:

```
docker compose stop      # conserva los datos
docker compose down -v   # borra la base; la próxima vez parte con los datos de prueba
```

## Si algo falla

| Síntoma | Solución |
| --- | --- |
| `docker compose falló` | Abre Docker Desktop y espera a que diga "running" |
| Una ventana dice `Port 808x was already in use` | Quedó un servicio encendido: ciérralo, o reinicia el computador |
| `JAVA_HOME` o `mvnw` no encontrado | Revisa que el JDK 21 esté en `C:\Program Files\Java\jdk-21` |
| El paso 10 no da `LEJOS` | La base tiene datos viejos de otra versión: `docker compose down -v` y enciende de nuevo |

## Usuarios de prueba

Contraseña `Demo1234` para todos: `camila.explora@ejemplo.cl` (cliente), `contenido@ejemplo.cl` (creador),
`admin@ejemplo.cl` (administrador) y `pendiente.demo@ejemplo.cl` (cuenta en revisión).

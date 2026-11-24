# Backend de Aprendo IA Jugando en Santiago

Backend propio de la app (BKD-01 a BKD-07 del ERS): tres microservicios en **Spring Boot 4.2** con **Java 21**,
un **API Gateway** y una base **MySQL 8.4**. Todo corre en **Docker**: un contenedor por servicio.

```
App Android (Retrofit)
        │  http://IP-del-computador:8080 (teléfono en el punto de acceso) · http://10.0.2.2:8080 (emulador)
        ▼
  api-gateway :8080 ──┬──▶ ms-usuarios  :8081 ──▶ MySQL triskeledu_usuarios
                      ├──▶ ms-contenido :8082 ──▶ MySQL triskeledu_contenido
                      └──▶ ms-progreso  :8083 ──▶ MySQL triskeledu_progreso
```

| Proyecto | Responsable | Qué hace |
| --- | --- | --- |
| `api-gateway` | Simón | Única entrada para la app; reenvía cada ruta a su servicio. No tiene lógica ni base |
| `ms-usuarios` | Gabriel | Registro, inicio de sesión con token, perfil, recuperación y solicitudes de creador (BKD-02) |
| `ms-contenido` | Simón | Puntos de interés, cápsulas, códigos QR y activación (BKD-03) |
| `ms-progreso` | Catalina | Escaneos, cápsulas vistas, selfies, comentarios y ranking (BKD-04) |

Cada servicio es dueño de su base: ninguno lee las tablas de otro. Cuando necesita un dato ajeno, lo pide por HTTP
(por ejemplo, `ms-contenido` pregunta a `ms-progreso` si un punto tiene escaneos antes de eliminarlo, RN-30).

## Requisitos

- **Docker Desktop** encendido. Con eso basta para compilar, probar y ejecutar todo: no hace falta Java ni Maven en el
  computador. Las imágenes están fijadas por versión y digest (`@sha256`), así el resultado es el mismo en cualquier equipo:

  | Imagen | Para qué |
  | --- | --- |
  | `maven:3.9.16-eclipse-temurin-21` | Compilar y probar (Maven 3.9.16, JDK 21.0.12) |
  | `eclipse-temurin:21.0.12.1_1-jre` | Ejecutar cada servicio (solo Java 21.0.12) |
  | `mysql:8.4.9` | Base de datos |

## Cómo ejecutar

```
docker compose up -d --build
```

| Contenedor | Imagen | Puerto hacia fuera |
| --- | --- | --- |
| `triskeledu-mysql` | `mysql:8.4` | 3306, solo en este computador (127.0.0.1) |
| `triskeledu-ms-usuarios` | `ms-usuarios/Dockerfile` | — |
| `triskeledu-ms-contenido` | `ms-contenido/Dockerfile` | — |
| `triskeledu-ms-progreso` | `ms-progreso/Dockerfile` | — |
| `triskeledu-gateway` | `api-gateway/Dockerfile` | **8080**, en todas las redes (el teléfono entra por aquí) |

Cada `Dockerfile` tiene dos etapas: `maven:3.9-eclipse-temurin-21` compila el `.jar` y `eclipse-temurin:21-jre`
lo ejecuta. Dentro de la red de Docker los servicios se encuentran por su nombre (`http://ms-contenido:8082`);
desde fuera solo se ve el gateway. `docker-compose.yml` espera a que MySQL y los tres servicios estén sanos antes
de abrir el gateway. La primera vez se crean las tres bases (`mysql/init.sql`). Para empezar de cero: `docker compose down -v`.

Comprobar: <http://localhost:8080/actuator/health> y, con un token, `GET http://localhost:8080/api/puntos`.

Atajo: `.\demo\iniciar-todo.ps1` enciende todo, espera a que responda y muestra la IP que hay que escribir en la app;
`.\demo\demo-en-vivo.ps1` recorre el sistema paso a paso (registro, roles, escaneos, ranking, RN-30).
Guía completa para la defensa, con el celular como punto de acceso: [`demo/GUIA-DEMO.md`](demo/GUIA-DEMO.md).

Para desarrollar un servicio sin Docker: `docker compose up -d mysql` y, en su carpeta, `mvnw.cmd spring-boot:run`
(con los otros servicios en Docker, apaga antes el contenedor del que vas a correr: `docker compose stop ms-progreso`).

`ms-contenido` llena su base la primera vez con los mismos 16 puntos y 17 cápsulas de `DatosPrueba.kt`
(mismos UUID), así lo que el teléfono tiene en Room calza con el servidor.

## Pruebas (BKD-07)

```
.\demo\probar-todo.ps1
```

Corre las pruebas de los cuatro servicios dentro de Docker, con Maven 3.9.16 y Java 21.0.12: no hace falta
tenerlos instalados. Usan H2 en memoria, sin MySQL. Con el JDK 21 instalado también sirve `mvnw.cmd test` en cada carpeta.

Cada servicio prueba sus reglas de negocio con Mockito y la API completa
con MockMvc, incluidos los 401 y 403:

| Servicio | Pruebas |
| --- | --- |
| api-gateway | 3 (`ServicioCaidoFiltroTest`: 503 si un servicio no responde, EXC-06) |
| ms-usuarios | 22 (`CuentaServiceTest`, `UsuariosApiTest`) |
| ms-contenido | 29 (`PuntoServiceTest`, `CapsulaServiceTest`, `ContenidoApiTest`) |
| ms-progreso | 24 (`EscaneoServiceTest`, `ReglasProgresoTest`, `ProgresoApiTest`) |

## Token (BKD-05)

`ms-usuarios` firma el token al iniciar sesión; los demás servicios solo lo verifican. Todos comparten la clave
`triskeledu.jwt.secreto` (variable de entorno `JWT_SECRETO`, 32 caracteres o más).

| Campo | Valor |
| --- | --- |
| Algoritmo | HS256 |
| `sub` | id del usuario (el mismo UUID de Room) |
| `rol` | `CLIENTE`, `CREADOR` o `ADMINISTRADOR` |
| `exp` | vencimiento (EXC-07: al vencer, la app pide iniciar sesión de nuevo) |

La app lo envía en cada petición: `Authorization: Bearer <token>`.

| Respuesta | Cuándo |
| --- | --- |
| 401 | Sin token, vencido o con firma inválida |
| 403 | El rol o el dueño no permiten la operación (por ejemplo, un cliente que crea un punto) |

## Endpoints

Todas las rutas van a través del gateway (`http://localhost:8080`).

### ms-contenido (puntos y cápsulas)

| Método | Ruta | Quién | Respuesta |
| --- | --- | --- | --- |
| GET | `/api/puntos` | Todos | 200: cliente ve Activos; creador, además Sin cápsula; admin, todos (RN-15) |
| GET | `/api/puntos/{id}` | Todos | 200, o 404 si no existe o el rol no lo ve |
| GET | `/api/puntos/qr/{codigo}` | Todos | 200, o 404 "Este código no es de Aprendo IA" |
| POST | `/api/puntos` | Admin | 201. Sin `codigoQr`, genera el siguiente `TRISKEL-PI-NNN`. Nace Inactivo o Sin cápsula |
| PUT | `/api/puntos/{id}` | Admin | 200 |
| PATCH | `/api/puntos/{id}/activo` | Admin | 200, o 409 "Para activarlo falta: …" (RN-14) |
| PUT | `/api/puntos/{id}/capsula` | Admin, creador | 200 (queda Inactivo), 403 si la cápsula es de otro creador (RN-28) |
| DELETE | `/api/puntos/{id}` | Admin | 204, 409 si tiene escaneos (RN-30), 503 si ms-progreso no responde |
| GET | `/api/capsulas` | Todos | 200: creador ve las suyas; admin, todas; cliente, las publicadas |
| GET | `/api/capsulas/{id}` | Todos | 200 o 404 |
| POST | `/api/capsulas` | Creador | 201 en BORRADOR |
| PUT | `/api/capsulas/{id}` | Creador dueño | 200; solo un borrador |
| POST | `/api/capsulas/{id}/publicar` | Creador dueño | 200 |
| POST | `/api/capsulas/{id}/retirar` | Creador dueño | 200, o 409 "Pide al administrador que lo desactive" (RN-21) |
| DELETE | `/api/capsulas/{id}` | Creador dueño | 204; solo un borrador |

Ejemplo de punto (mismos campos que `PuntoInteres.kt`, más el estado calculado):

```json
{
  "id": "4e2a401d-572c-52e2-a9d5-bb847e2fedf5",
  "nombre": "Palacio de La Moneda",
  "descripcion": "Sede de la Presidencia de la República de Chile.",
  "tipo": "AIPC",
  "latitud": -33.44294, "longitud": -70.65388, "altitud": 537.0,
  "imagenUri": "android.resource://com.cookingplastic.triskeledu/drawable/punto_placeholder",
  "descubreMasUrl": "https://es.wikipedia.org/wiki/Palacio_de_La_Moneda",
  "codigoQr": "TRISKEL-PI-001",
  "capsulaId": "26ad7dd3-f096-5aa5-9af8-bd960eb2b377",
  "activo": true,
  "actualizadoEn": 1790866800000,
  "estado": "ACTIVO"
}
```

### Errores

Todos los servicios responden los errores con el mismo formato, para que la app muestre el mensaje bajo cada campo
(RN-18):

```json
{ "error": "Revisa los datos enviados", "campos": { "nombre": "El nombre es obligatorio" } }
```

| Código | Significado |
| --- | --- |
| 400 | Falla una validación (`campos` trae el mensaje de cada campo) o el JSON no es válido |
| 404 | No existe |
| 409 | Choca con una regla de negocio o con un dato único |
| 503 | Otro microservicio no respondió (EXC-06) |

### ms-usuarios (registro, sesión, perfil y solicitudes)

| Método | Ruta | Quién | Respuesta |
| --- | --- | --- | --- |
| POST | `/api/auth/registro` | Sin token | 201 con token. Con `quiereSerCreador: true`, sin token y `cuentaEnRevision: true` (RN-29) |
| POST | `/api/auth/login` | Sin token | 200 con token, 401 "Correo o contraseña incorrectos" (RN-19). En revisión: sin token |
| POST | `/api/auth/recuperar` | Sin token | 202 siempre. El código de 6 dígitos queda en el log del servicio (no hay correo) |
| POST | `/api/auth/restablecer` | Sin token | 204, o 400 "El código no es válido o ya venció" (15 min, 5 intentos) |
| GET | `/api/usuarios/yo` | Todos | 200 con el perfil (P15) |
| PUT | `/api/usuarios/yo` | Todos | 200, 409 "Ese nombre ya está en uso" |
| PUT | `/api/usuarios/yo/clave` | Todos | 204, 400 "La contraseña actual no es correcta" |
| GET/PUT | `/api/usuarios/yo/preferencias` | Todos | 200 (P08). `nivelMaximoAlcanzado` nunca baja (RN-33) |
| POST | `/api/usuarios/nombres` | Servicios | `{"ids": [...]}` → `{id: username}`. Lo usa ms-progreso |
| GET | `/api/solicitudes` | Admin | 200: pendientes, la más antigua primero (P22) |
| POST | `/api/solicitudes/{usuarioId}/aprobar` | Admin | 200 como CREADOR; 409 "Esta solicitud ya fue respondida" (EXC-09) |
| POST | `/api/solicitudes/{usuarioId}/rechazar` | Admin | 200 como CLIENTE; 409 igual que arriba |

Ejemplo de sesión:

```json
{ "token": "eyJhbGciOiJIUzI1NiJ9…", "expiraEn": 1795043200000, "cuentaEnRevision": false,
  "usuario": { "id": "0b649aaf-8a45-5034-88ad-d6afaa6a408f", "username": "camila_explora",
               "correo": "camila.explora@ejemplo.cl", "rol": "CLIENTE", "creadoEn": 1790866800000 } }
```

Usuarios de prueba (los de `DatosPrueba.kt`, contraseña `Demo1234`): `camila.explora@ejemplo.cl` (cliente),
`contenido@ejemplo.cl` (creador), `admin@ejemplo.cl` (administrador), `pendiente.demo@ejemplo.cl` (en revisión).

### ms-progreso (escaneos, comentarios y ranking)

| Método | Ruta | Quién | Respuesta |
| --- | --- | --- | --- |
| POST | `/api/escaneos/sincronizar` | Todos | Lista de filas de `progreso_puntos` → una `RespuestaRegistro` por fila (ESC-02, EXC-08) |
| GET | `/api/escaneos/existe?puntoId=` | Servicios | `{"existe": true}`. Lo usa ms-contenido antes de eliminar (RN-30) |
| GET | `/api/progreso/yo` | Todos | 200: el progreso confirmado del usuario, para cargarlo en otro teléfono |
| GET | `/api/progreso/vistas?puntoId=` | Creador, admin | `{"vistas": 4}`: veces que la cápsula se vio completa (P17-B) |
| GET | `/api/comentarios?puntoId=` | Todos | 200: del más nuevo al más antiguo, con `username` (D-16) |
| POST | `/api/comentarios/sincronizar` | Todos | Una `RespuestaRegistro` por comentario (BKD-06) |
| DELETE | `/api/comentarios/{id}` | Autor, admin | 204, 403 si es de otro |
| GET | `/api/ranking?periodo=MES\|SIEMPRE` | Todos | 20 primeros con empates, y `miPosicion` aunque no esté entre ellos (LUG-06) |

La sincronización revisa lo mismo que `ReglaSincronizacion.kt` en la app: el lugar existe (lo pregunta a
ms-contenido), el usuario no lo tenía ya, y el escaneo se hizo a **100 m o menos**. Los puntos (10, 50 y 20) los
calcula el servidor; no se aceptan los que mande el teléfono. Reenviar la misma fila con la cápsula vista o la
selfie suma esos puntos una sola vez.

```json
[ { "id": "e1", "aceptado": true,  "motivo": null },
  { "id": "e2", "aceptado": false, "motivo": "LEJOS" } ]
```

`motivo` es uno de `LEJOS`, `DUPLICADO`, `LUGAR_DESCONOCIDO` o `TEXTO_INVALIDO` (`MotivoRechazo` de `ServidorApi.kt`).

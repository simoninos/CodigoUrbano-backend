# Backend de Aprendo IA Jugando en Santiago

> Incluye **Eureka** (registro de servicios, `eureka-server/`, puerto 8761) y **Kafka** (eventos de escaneo entre `ms-progreso` y `ms-contenido`). Ver [Eureka y Kafka](#eureka-y-kafka-bkd-08-y-bkd-09).

Backend propio de la app (BKD-01 a BKD-09 del ERS): tres microservicios en **Spring Boot 4.2** con **Java 21**,
un **API Gateway**, un registro de servicios **Eureka**, un broker **Kafka** y una base **MySQL 8.4**. Todo corre en
**Docker**: un contenedor por servicio.

```
App Android (Retrofit)
        │  la app encuentra sola el gateway en la red (GET /api/descubrimiento) · Local: 10.0.2.2:8090 (emulador)
        ▼
  api-gateway :8090 ──┬──▶ lb://ms-usuarios  :8081 ──▶ MySQL triskeledu_usuarios
        │             ├──▶ lb://ms-contenido :8082 ──▶ MySQL triskeledu_contenido
        │             └──▶ lb://ms-progreso  :8083 ──▶ MySQL triskeledu_progreso
        │                        │ escaneo aceptado          ▲ visitas por punto
        ▼                        └──────▶ Kafka ─────────────┘ (ms-contenido escucha)
  eureka-server :8761  ◀── todos se registran por nombre; el gateway busca ahí las instancias
```

| Proyecto | Responsable | Qué hace |
| --- | --- | --- |
| `api-gateway` | Simón | Única entrada para la app; reenvía cada ruta a su servicio (por su nombre en Eureka) y responde `/api/descubrimiento`. No tiene lógica ni base |
| `eureka-server` | Gabriel | Registro de servicios: cada servicio se anota con su nombre al encender (BKD-08) |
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
  | `apache/kafka:3.9.1` | Broker de eventos (modo KRaft, un nodo) |

## Cómo levantar los servicios

Todos los comandos se ejecutan en PowerShell, en esta carpeta (`Backend`, donde está `docker-compose.yml`).

**1. Abrir Docker Desktop** y esperar a que diga *Engine running*.

**2. Encender todo**, de una de estas dos formas:

```powershell
.\demo\iniciar-todo.ps1              # recomendado: construye, enciende, espera y muestra la IP
.\demo\iniciar-todo.ps1 -DesdeCero   # igual, pero borra la base y vuelve a los datos de prueba
```

```powershell
docker compose up -d --build        # lo mismo a mano
```

La primera vez tarda unos minutos, porque descarga las imágenes y las dependencias de Maven. Después solo se
reconstruye lo que cambió. `docker-compose.yml` espera a que MySQL y los tres servicios estén sanos antes de abrir
el gateway. La primera vez también se crean las tres bases (`mysql/init.sql`) y se cargan los datos de prueba.

**3. Comprobar que está todo arriba:**

```powershell
docker compose ps                                   # los 7 contenedores deben decir (healthy)
Invoke-RestMethod http://localhost:8090/actuator/health   # status: UP
```

| Contenedor | Imagen | Puerto hacia fuera |
| --- | --- | --- |
| `triskeledu-mysql` | `mysql:8.4.9` | 3306, solo en este computador (127.0.0.1) |
| `triskeledu-eureka` | `eureka-server/Dockerfile` | 8761, solo en este computador (panel de Eureka) |
| `triskeledu-kafka` | `apache/kafka:3.9.1` | — |
| `triskeledu-ms-usuarios` | `ms-usuarios/Dockerfile` | — |
| `triskeledu-ms-contenido` | `ms-contenido/Dockerfile` | — |
| `triskeledu-ms-progreso` | `ms-progreso/Dockerfile` | — |
| `triskeledu-gateway` | `api-gateway/Dockerfile` | **8090**, en todas las redes (el teléfono entra por aquí) |

Los servicios se registran en Eureka y se encuentran por su nombre (`lb://ms-contenido`), tanto el gateway como los
microservicios entre ellos: nadie conoce la IP ni el puerto de otro. Desde fuera solo se ve el gateway.

**4. Conectar la app.** No se escribe ninguna IP. En la opción **Servidor** de la app: con **Local** encendido usa el
backend de este computador (emulador, o teléfono por USB con `adb reverse tcp:8090 tcp:8090`); con **Local**
apagado la app busca sola el gateway en la red del celular y lo reconoce por `GET /api/descubrimiento`. La guía con el celular como
punto de acceso está en [`demo/GUIA-DEMO.md`](demo/GUIA-DEMO.md).

### Comandos útiles

| Para… | Comando |
| --- | --- |
| Ver el log de un servicio | `docker compose logs -f ms-progreso` |
| Reconstruir uno tras cambiar su código | `docker compose up -d --build ms-progreso` |
| Reiniciar uno | `docker compose restart ms-progreso` |
| Apagar todo (los datos se conservan) | `docker compose stop` |
| Apagar y borrar la base | `docker compose down -v` |
| Entrar a MySQL | `docker exec -it triskeledu-mysql mysql -utriskeledu -ptriskeledu` |

Para desarrollar un servicio sin Docker (requiere JDK 21), deja MySQL en Docker con `docker compose up -d mysql`,
apaga el contenedor del servicio (`docker compose stop ms-progreso`) y ejecútalo en su carpeta con
`mvnw.cmd spring-boot:run`.

`ms-contenido` llena su base la primera vez con los mismos 16 puntos y 17 cápsulas de `DatosPrueba.kt`
(mismos UUID), así lo que el teléfono tiene en Room calza con el servidor.

## Cómo probar los servicios (BKD-07)

### 1. Pruebas unitarias

```powershell
.\demo\probar-todo.ps1
```

Corre las pruebas de los cinco proyectos dentro de Docker (etapa `pruebas` de cada `Dockerfile`), con Maven 3.9.16
y Java 21.0.12, así que no hace falta tenerlos instalados. Usan H2 en memoria y no necesitan MySQL ni los servicios
encendidos. Al final debe decir **"Todas las pruebas pasaron: 124 en los cinco proyectos"**. Si algo falla, muestra
el servicio y las líneas del error.

Para probar un solo servicio:

```powershell
docker build --target pruebas --no-cache-filter pruebas --progress plain ms-progreso
```

Con el JDK 21 instalado también se puede, en la carpeta del servicio:

```powershell
.\mvnw.cmd test                       # todas las pruebas de ese servicio
.\mvnw.cmd test -Dtest=PuntoServiceTest   # una sola clase
```

Cada servicio prueba sus reglas de negocio con Mockito y la API completa con MockMvc, incluidos los 401 y 403:

| Servicio | Pruebas |
| --- | --- |
| eureka-server | 2 (`EurekaServerApplicationTests`: el registro responde, BKD-08) |
| api-gateway | 6 (`ServicioCaidoFiltroTest`: 503 si un servicio no responde, EXC-06; `DescubrimientoYRutasTest`: `lb://` y `/api/descubrimiento`, BKD-08) |
| ms-usuarios | 33 (`CuentaServiceTest`, `UsuariosApiTest`, `VerificadorAtestacionTest`) |
| ms-contenido | 38 (`ServiciosPorNombreTest`: llama a ms-progreso por su nombre, BKD-08; `PuntoServiceTest`, `CapsulaServiceTest`, `ContenidoApiTest`, `VisitasPorPuntoTest`, `VisitasApiTest`) |
| ms-progreso | 45 (`ServiciosPorNombreTest`: llama a ms-contenido y ms-usuarios por su nombre, BKD-08; `EscaneoServiceTest`, `ReglasProgresoTest`, `ProgresoApiTest`, `SeguridadEscaneosTest`, `PublicadorEscaneosTest`) |

### 2. Prueba del sistema completo

Con los servicios encendidos:

```powershell
.\demo\demo-en-vivo.ps1            # paso a paso, con pausas para explicar
.\demo\demo-en-vivo.ps1 -SinPausa  # de corrido; termina con el total de comprobaciones correctas
```

Recorre el sistema a través del gateway: registro, inicio de sesión, roles (401 y 403), puntos y cápsulas,
escaneos aceptados y rechazados, ranking y RN-30.

### 3. Probar un endpoint a mano

Todas las rutas, menos `/api/auth/**`, piden token. Con PowerShell:

```powershell
$login = @{ correo = 'admin@ejemplo.cl'; clave = 'Demo1234' } | ConvertTo-Json
$token = (Invoke-RestMethod -Method Post -Uri http://localhost:8090/api/auth/login -ContentType 'application/json' -Body $login).token
Invoke-RestMethod http://localhost:8090/api/puntos -Headers @{ Authorization = "Bearer $token" }
```

Sin el encabezado `Authorization`, la misma petición responde 401. Los usuarios de prueba están en la sección de
ms-usuarios, más abajo.

## Eureka y Kafka (BKD-08 y BKD-09)

**Eureka (registro de servicios).** `eureka-server` es el registro: al encender, cada microservicio y el gateway se
anotan con su nombre (`spring.application.name`) y renuevan su registro cada 10 s. El gateway enruta a
`lb://ms-usuarios`, `lb://ms-contenido` y `lb://ms-progreso`: le pide a Eureka las instancias de ese nombre y reparte
entre ellas, así que no necesita sus IP ni sus puertos y un servicio caído sale de la lista en segundos.

- Panel: http://localhost:8761 (deben aparecer `API-GATEWAY`, `MS-USUARIOS`, `MS-CONTENIDO` y `MS-PROGRESO` en `UP`).
- `GET http://localhost:8090/api/descubrimiento` responde `{"servicio":"codigourbano-gateway","registro":"eureka","servicios":[…]}`
  con los servicios que Eureka tiene registrados. Con esa respuesta la app reconoce el gateway en la red sin que nadie
  escriba la IP.
- Sin Eureka (por ejemplo, un servicio desde el IDE) el servicio reintenta registrarse, y se puede fijar la dirección
  de otro con `USUARIOS_URL`, `CONTENIDO_URL` o `PROGRESO_URL` (`http://localhost:8082`).

**Los microservicios conversan entre ellos por su nombre.** `ClientePorNombre` agrega el balanceador de Spring Cloud
(`LoadBalancerInterceptor`) al `RestClient`: con `lb://ms-contenido`, en cada petición le pide a Eureka una instancia de
ese nombre. `docker-compose.yml` no tiene ninguna dirección fija de un servicio a otro.

| Quién llama | A quién | Para qué | Archivo |
| --- | --- | --- | --- |
| ms-progreso | `lb://ms-contenido` | lugar, actividades y código QR del escaneo | `ms-progreso/.../client/ContenidoCliente.java` |
| ms-progreso | `lb://ms-usuarios` | nombres del ranking y de los comentarios | `ms-progreso/.../client/UsuariosCliente.java` |
| ms-contenido | `lb://ms-progreso` | si un lugar tiene escaneos antes de borrarlo | `ms-contenido/.../client/ProgresoCliente.java` |

Si el otro servicio está apagado, la petición responde 503 (EXC-06); los nombres quedan vacíos y lo demás sigue. Cuando
vuelve, se encuentra solo en segundos (la lista de instancias se actualiza cada 5 s).

**Dónde está cada cosa**

| Pieza | Archivo |
| --- | --- |
| Servidor Eureka (puerto 8761) | `eureka-server/` (`EurekaServerApplication.java` con `@EnableEurekaServer`, `application.properties`, `Dockerfile`) |
| Cliente Eureka de cada servicio | dependencia `spring-cloud-starter-netflix-eureka-client` en `api-gateway/pom.xml`, `ms-usuarios/pom.xml`, `ms-contenido/pom.xml` y `ms-progreso/pom.xml`; propiedades `eureka.*` al final de su `src/main/resources/application.properties` |
| Llamadas entre microservicios por nombre (`lb://…`) | `client/ClientePorNombre.java` en `ms-progreso` y `ms-contenido`; `triskeledu.*.url` en su `application.properties` |
| Rutas por nombre del gateway (`lb://…`) | `api-gateway/src/main/resources/application.properties` |
| Descubrimiento para la app | `api-gateway/src/main/java/com/cookingplastic/triskeledu/gateway/DescubrimientoController.java` (`GET /api/descubrimiento`) |
| Productor Kafka (escaneo aceptado) | `ms-progreso/src/main/java/com/cookingplastic/triskeledu/progreso/evento/PublicadorEscaneos.java`, enganchado en `model/ProgresoPunto.java` con `@EntityListeners` |
| Consumidor Kafka (visitas por punto) | `ms-contenido/src/main/java/com/cookingplastic/triskeledu/contenido/evento/VisitasPorPunto.java` y `controller/VisitasController.java` (`GET /api/puntos/visitas`) |
| Configuración Kafka | dependencia `spring-boot-starter-kafka` y propiedades `triskeledu.kafka.*` y `spring.kafka.*` en `ms-progreso` y `ms-contenido` |
| Contenedores | servicios `eureka-server` y `kafka` en `docker-compose.yml` (variables `EUREKA_URL`, `KAFKA_HABILITADO` y `KAFKA_SERVIDORES`) |
| Pruebas | `eureka-server/src/test/.../EurekaServerApplicationTests.java`, `api-gateway/src/test/.../DescubrimientoYRutasTest.java`, `client/ServiciosPorNombreTest.java` en `ms-progreso` y `ms-contenido`, `ms-progreso/src/test/.../evento/PublicadorEscaneosTest.java`, `ms-contenido/src/test/.../evento/VisitasPorPuntoTest.java` y `controller/VisitasApiTest.java` |

**Kafka (eventos).** Cuando `ms-progreso` guarda un escaneo nuevo y aceptado, publica un evento en el tópico
`codigourbano.escaneos` (`PublicadorEscaneos`, con el punto como llave). `ms-contenido` lo escucha
(`VisitasPorPunto`) y cuenta las visitas de cada punto: `GET /api/puntos/visitas` (con token). `ms-progreso` no llama a
`ms-contenido` para avisar: publica el evento y quien lo necesita lo escucha. Las semillas de la carga inicial
también se publican al encender, así que el conteo parte con esas visitas.

- Se activa con `KAFKA_HABILITADO=true` (así viene en `docker-compose.yml`). Sin broker, o en las pruebas, queda apagado
  y el escaneo se guarda igual.
- Para ver los eventos: `docker exec triskeledu-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic codigourbano.escaneos --from-beginning`

## Token (BKD-05)

`ms-usuarios` firma el token al iniciar sesión; los demás servicios solo lo verifican. Todos comparten la clave
`triskeledu.jwt.secreto` (variable de entorno `JWT_SECRETO`, 32 caracteres o más).

Variables de la seguridad de los escaneos (en `docker-compose.yml`; todas tienen un valor para la demo):

| Variable | Servicio | Uso |
| --- | --- | --- |
| `QR_SECRETO` | ms-contenido, ms-progreso | Clave HMAC con que se firma el QR impreso (SEG-03). Si cambia, hay que volver a descargar los QR |
| `INTEGRIDAD_MODO` | ms-progreso | `registrar` (por defecto): un escaneo sin la firma del teléfono se acepta y queda sospechoso. `estricto`: se rechaza con `APP_NO_VERIFICADA` (SEG-05) |
| `FIRMA_APP` | ms-usuarios | SHA-256 del certificado con que se firma el APK (`almacen-claves/triskeledu.jks`). Key Attestation solo acepta la app firmada con él |

| Campo | Valor |
| --- | --- |
| Algoritmo | HS256 |
| `sub` | id del usuario (el mismo UUID de Room) |
| `rol` | `CLIENTE`, `CREADOR` o `ADMINISTRADOR` |
| `exp` | vencimiento (EXC-07: al vencer, la app pide iniciar sesión de nuevo) |
| `dispositivo` | clave pública del teléfono que pasó Key Attestation (SEG-05). No va si el teléfono no se verificó |

La app lo envía en cada petición: `Authorization: Bearer <token>`.

| Respuesta | Cuándo |
| --- | --- |
| 401 | Sin token, vencido o con firma inválida |
| 403 | El rol o el dueño no permiten la operación (por ejemplo, un cliente que crea un punto) |

## Endpoints

Todas las rutas van a través del gateway (`http://localhost:8090`).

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

**QR firmado (SEG-03).** La base guarda `TRISKEL-PI-001`, pero al administrador y al creador dueño de la cápsula del
punto `codigoQr` les llega con la firma: `TRISKEL-PI-001.` + los 16 primeros caracteres del HMAC-SHA256 del código con
`QR_SECRETO` (Base64url). Ese es el texto que se imprime en el QR. Los demás reciben el código sin firma, para no poder
fabricar el QR de un lugar en que no estuvieron. `/api/puntos/qr/{codigo}` acepta las dos formas.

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
| GET | `/api/auth/desafio` | Sin token | `{"desafio": "…", "expiraEn": …}`: 32 bytes al azar, sirven una vez y por 5 minutos (SEG-05) |
| POST | `/api/auth/login` | Sin token | 200 con token, 401 "Correo o contraseña incorrectos" (RN-19). En revisión: sin token. Opcionales: `desafio` y `atestacion` (la cadena de certificados de Key Attestation, en Base64) |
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

**Key Attestation (SEG-05).** Si el inicio de sesión trae `desafio` y `atestacion`, `VerificadorAtestacion` revisa
que cada certificado esté firmado por el siguiente y el último sea una de las raíces de Google
(`src/main/resources/atestacion/raices-google.pem`), que el desafío sea el que se entregó, que la clave esté en el chip
de seguridad, que el teléfono tenga el bootloader bloqueado y el arranque verificado, y que la clave la haya pedido
`com.cookingplastic.triskeledu` firmada con `FIRMA_APP`. Si todo cuadra, la clave pública va en el claim
`dispositivo` del token. Si algo falla, el inicio de sesión funciona igual, pero sin ese claim (queda en el log).

Usuarios de prueba (los de `DatosPrueba.kt`, contraseña `Demo1234`): `camila.explora@ejemplo.cl` (cliente),
`contenido@ejemplo.cl` (creador), `admin@ejemplo.cl` (administrador), `pendiente.demo@ejemplo.cl` (en revisión).

### ms-progreso (escaneos, comentarios y ranking)

| Método | Ruta | Quién | Respuesta |
| --- | --- | --- | --- |
| POST | `/api/escaneos/sincronizar` | Todos | Lista de filas de `progreso_puntos` → una `RespuestaRegistro` por fila (ESC-02, EXC-08) |
| GET | `/api/escaneos/sospechosos` | Admin | 200: escaneos aceptados con algo raro (`sospecha`), el más reciente primero (SEG-02) |
| GET | `/api/escaneos/existe?puntoId=` | Servicios | `{"existe": true}`. Lo usa ms-contenido antes de eliminar (RN-30) |
| GET | `/api/progreso/yo` | Todos | 200: el progreso confirmado del usuario, para cargarlo en otro teléfono |
| GET | `/api/progreso/vistas?puntoId=` | Creador, admin | `{"vistas": 4}`: veces que la cápsula se vio completa (P17-B) |
| GET | `/api/comentarios?puntoId=` | Todos | 200: del más nuevo al más antiguo, con `username` (D-16) |
| POST | `/api/comentarios/sincronizar` | Todos | Una `RespuestaRegistro` por comentario (BKD-06) |
| DELETE | `/api/comentarios/{id}` | Autor, admin | 204, 403 si es de otro |
| GET | `/api/ranking?periodo=MES\|SIEMPRE` | Todos | 20 primeros con empates, y `miPosicion` aunque no esté entre ellos (LUG-06) |

La sincronización revisa, en este orden: el lugar existe (lo pregunta a ms-contenido), el usuario no lo tenía ya, la
ubicación no venía de una app de GPS falso (`simulada`), el escaneo se hizo a **100 m o menos**, no hay un salto
imposible desde su escaneo anterior (más de 1 km a más de 150 km/h), el `codigoQr` leído trae la firma correcta de ese
lugar, y la `firma` del escaneo (ECDSA con la clave del claim `dispositivo`, sobre
`id|puntoId|escaneadoEn|latitud|longitud|codigoQr|simulada`) es válida. Si no hay firma, depende de
`INTEGRIDAD_MODO`. Un escaneo aceptado con la precisión siempre igual, la altitud en cero, 5 escaneos con la misma
precisión o 6 en 10 minutos queda con `sospecha` (no se rechaza). Los puntos (10, 50 y 20) los
calcula el servidor; no se aceptan los que mande el teléfono. Reenviar la misma fila con la cápsula vista o la
selfie suma esos puntos una sola vez.

```json
[ { "id": "e1", "aceptado": true,  "motivo": null },
  { "id": "e2", "aceptado": false, "motivo": "LEJOS" } ]
```

`motivo` es uno de `LEJOS`, `DUPLICADO`, `LUGAR_DESCONOCIDO`, `TEXTO_INVALIDO`, `UBICACION_SIMULADA`,
`VELOCIDAD_IMPOSIBLE`, `QR_INVALIDO` o `APP_NO_VERIFICADA` (`MotivoRechazo` de `ServidorApi.kt`).

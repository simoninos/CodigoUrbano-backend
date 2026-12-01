# Eureka (BKD-08): registro de servicios. Todo ocurre dentro de Docker: no depende del Java ni del Maven del computador.
# Las imágenes están fijadas por versión y por digest (sha256), así se construye igual en cualquier equipo y fecha.

# Etapa 1: compilar con Maven 3.9.16 y Java 21.0.12 (JDK)
FROM maven:3.9.16-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320 AS compilacion
WORKDIR /src
COPY pom.xml ./
# primero las dependencias: Docker las guarda en caché y no las baja de nuevo si solo cambia el código
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B package -DskipTests

# Etapa opcional: las pruebas unitarias con el mismo Maven y Java (base H2 en memoria, sin MySQL).
# No se construye al encender el backend; se usa con demo\probar-todo.ps1 o: docker build --target pruebas eureka-server
FROM compilacion AS pruebas
RUN mvn -B test

# Etapa 2: ejecutar el .jar de Spring Boot con Java 21.0.12 (solo JRE, imagen más liviana)
FROM eclipse-temurin:21.0.12.1_1-jre@sha256:f37956012e0cb88400e5b3689aeae2d2d735364c1922ae2225536163b5a99f56
WORKDIR /app
COPY --from=compilacion /src/target/*.jar app.jar
# la hora de Chile para el ranking "este mes" y las fechas de los escaneos
ENV JAVA_TOOL_OPTIONS="-Duser.timezone=America/Santiago"
EXPOSE 8761
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

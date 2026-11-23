# ms-contenido (BKD-03). Dos etapas: Maven compila dentro de Docker (no hace falta JDK en el computador)
# y la imagen final solo lleva el .jar sobre un Java 21 liviano.
# Etapa 1: imagen oficial de Maven con Java 21 (JDK)
FROM maven:3.9-eclipse-temurin-21 AS compilacion
WORKDIR /src
COPY pom.xml ./
# primero las dependencias: Docker las guarda en caché y no las baja de nuevo si solo cambia el código
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B package -DskipTests

# Etapa 2: solo Java 21 (JRE) para ejecutar el .jar de Spring Boot
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=compilacion /src/target/*.jar app.jar
# la hora de Chile para el ranking "este mes" y las fechas de los escaneos
ENV JAVA_TOOL_OPTIONS="-Duser.timezone=America/Santiago"
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

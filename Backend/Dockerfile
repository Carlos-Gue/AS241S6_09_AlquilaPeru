# ─── Stage 1: Build ──────────────────────────────────────────────────────────
# Maven + Java 21 para compilar el proyecto Spring Boot
FROM maven:3.9.9-eclipse-temurin-21 AS builder

WORKDIR /app

# Copiar pom.xml primero para aprovechar caché de dependencias
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copiar el código fuente y compilar (sin tests para agilizar el build)
COPY src ./src
RUN mvn clean package -DskipTests -B

# ─── Stage 2: Runtime ────────────────────────────────────────────────────────
# JRE mínimo para ejecutar el jar (~200MB vs ~500MB del JDK)
FROM eclipse-temurin:21-jre-alpine AS production

WORKDIR /app

# Copiar solo el jar generado
COPY --from=builder /app/target/backend-0.0.1-SNAPSHOT.jar app.jar

# Exponer el puerto del servidor (configurable por variable de entorno)
EXPOSE 8080

# Variables de entorno con valores por defecto (se sobreescriben en Render/docker-compose)
ENV PORT=8080
ENV MONGODB_URI=""
ENV CORS_ALLOWED_ORIGINS="*"

# Arrancar la aplicación
ENTRYPOINT ["java", "-jar", "app.jar"]

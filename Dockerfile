# 1. React-Frontend bauen (Vite schreibt nach ../src/main/resources/static)
FROM node:22-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend ./
RUN npm run build

# 2. Spring-Boot-JAR bauen, mit dem Frontend als statische Dateien
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline
COPY src src
COPY --from=frontend /app/src/main/resources/static src/main/resources/static
RUN ./mvnw -q -DskipTests package

# 3. Laufzeit-Image; Datenbank ueber DB_URL, DB_USER, DB_PASSWORD
FROM eclipse-temurin:25-jre
RUN useradd --system --no-create-home sportclub
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
USER sportclub
EXPOSE 27000
ENTRYPOINT ["java", "-jar", "app.jar"]

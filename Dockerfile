FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline
COPY src src
RUN ./mvnw -q -DskipTests package

FROM eclipse-temurin:25-jre
RUN useradd --system --no-create-home sportclub
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
USER sportclub
EXPOSE 27000
ENTRYPOINT ["java", "-jar", "app.jar"]

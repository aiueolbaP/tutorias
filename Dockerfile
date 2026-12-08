FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
ENV JAVA_TOOL_OPTIONS="-Xmx350m -Duser.timezone=America/Guayaquil"
# despliegue público: sin usuarios de prueba. ADMIN_PASSWORD, DB_URL, DB_USER y DB_PASSWORD se definen en la plataforma
ENV DEMO_USERS=false
CMD ["java", "-jar", "app.jar"]
FROM maven:3.9-eclipse-temurin-23 AS build
WORKDIR /app

# Copy Maven descriptor first to make dependency caching more effective
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Copy source and build the Spring Boot application
COPY src ./src
RUN mvn -B -DskipTests package

# Runtime stage
FROM eclipse-temurin:23-jre
WORKDIR /app

COPY --from=build /app/target/foodiehub-0.0.1-SNAPSHOT.jar app.jar

# Render provides PORT at runtime. Spring Boot must listen on that port.
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java ${JAVA_OPTS:-} -Dserver.port=${PORT:-8080} -jar app.jar"]

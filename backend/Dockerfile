FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests clean package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S fitraa && adduser -S fitraa -G fitraa

COPY --from=build /app/target/fitraa-backend-*.jar app.jar
COPY data ./data
RUN chown fitraa:fitraa app.jar && chown -R fitraa:fitraa /app/data

USER fitraa

EXPOSE 8080

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=72.0", "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=100", "-XX:ReservedCodeCacheSize=48m", "-Dspring.jmx.enabled=false", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]

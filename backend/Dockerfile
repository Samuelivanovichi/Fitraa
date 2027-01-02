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

ENV MALLOC_ARENA_MAX=2

EXPOSE 8080

# Engineered strictly for 512MB containers (Render Free Tier):
# SerialGC (~4MB overhead vs G1GC ~60MB), C1 JIT (TieredStopAtLevel=1 saves ~55MB code cache),
# hard 216MB heap + 112MB metaspace + 256KB stacks + aggressive OS heap shrinking -> ~270-330MB RSS steady state.
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-Xms96m", "-Xmx216m", "-XX:MaxMetaspaceSize=112m", "-XX:ReservedCodeCacheSize=28m", "-XX:MaxDirectMemorySize=24m", "-Xss256k", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-XX:MinHeapFreeRatio=10", "-XX:MaxHeapFreeRatio=25", "-XX:+ExitOnOutOfMemoryError", "-Dspring.jmx.enabled=false", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]

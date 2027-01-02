FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -B -q dependency:resolve

COPY src ./src
RUN mvn -B -Dmaven.test.skip=true clean package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S fitraa && adduser -S fitraa -G fitraa

COPY --from=build /app/target/fitraa-backend-*.jar app.jar
COPY data ./data
RUN chown fitraa:fitraa app.jar && chown -R fitraa:fitraa /app/data

USER fitraa

ENV MALLOC_ARENA_MAX=2

EXPOSE 8080

# Verified in strict 512MB Docker (--memory=512m --memory-swap=512m) with full 1,342-exercise catalog:
# - MaxMetaspaceSize=160m prevents startup Metaspace OOM while capping growth
# - Xms32m -Xmx144m + SerialGC + C1 JIT (TieredStopAtLevel=1) + MaxHeapFreeRatio=20 keeps heap compact
# - Unpooled Netty/noPreferDirect eliminates 40-60MB off-heap Lettuce direct buffer arena bloat
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-Xms32m", "-Xmx144m", "-XX:MaxMetaspaceSize=160m", "-XX:CompressedClassSpaceSize=32m", "-XX:ReservedCodeCacheSize=24m", "-XX:MaxDirectMemorySize=16m", "-Xss256k", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-XX:MinHeapFreeRatio=10", "-XX:MaxHeapFreeRatio=20", "-XX:+ExitOnOutOfMemoryError", "-Dio.netty.allocator.type=unpooled", "-Dio.netty.noPreferDirect=true", "-Dio.netty.allocator.numDirectArenas=0", "-Dio.netty.allocator.numHeapArenas=1", "-Dspring.jmx.enabled=false", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.jar"]

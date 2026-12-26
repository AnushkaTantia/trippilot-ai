# Builds any of the three Spring Boot services. The build context is the folder of the service.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -q -B package -DskipTests \
    && java -Djarmode=tools -jar target/*.jar extract --layers --launcher --destination layers

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -D -H app
# Dependencies change rarely, so they get their own layers.
COPY --from=build /build/layers/dependencies/ ./
COPY --from=build /build/layers/spring-boot-loader/ ./
COPY --from=build /build/layers/snapshot-dependencies/ ./
COPY --from=build /build/layers/application/ ./
USER app
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65 -XX:+UseSerialGC"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]

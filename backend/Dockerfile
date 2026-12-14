FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd --system --home /app archacode
WORKDIR /app
COPY --from=build /build/target/archacode-api-*.jar app.jar
USER archacode
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --retries=4 \
  CMD bash -c "exec 3<>/dev/tcp/127.0.0.1/8080" || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]

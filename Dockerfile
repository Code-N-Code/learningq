# Build with the same Java major version as pom.xml.
FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /build

COPY pom.xml mvnw ./
COPY .mvn/wrapper/maven-wrapper.properties .mvn/wrapper/maven-wrapper.properties
RUN chmod +x mvnw

COPY src/main/ src/main/
# Image creation does not run tests or require database/mail credentials.
RUN ./mvnw --batch-mode --no-transfer-progress -Dmaven.test.skip=true package \
    && cp target/*.jar /build/app.jar

# Only the runtime and executable JAR are shipped in the final image.
FROM eclipse-temurin:25-jre-noble AS runtime
WORKDIR /app

RUN groupadd --system --gid 10001 learningq \
    && useradd --system --uid 10001 --gid learningq \
       --home-dir /app --no-create-home --shell /usr/sbin/nologin learningq

COPY --from=build --chown=10001:10001 /build/app.jar /app/app.jar

# Cloud Run provides PORT; application.properties already reads it.
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8080
USER 10001:10001

ENTRYPOINT ["java", "-jar", "/app/app.jar"]

# ---- build stage ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# Root reactor POM
COPY pom.xml ./
COPY votingapp-common/ votingapp-common/
COPY api-gateway/pom.xml            api-gateway/pom.xml
COPY identity-service/pom.xml       identity-service/pom.xml
COPY auth-service/pom.xml           auth-service/pom.xml
COPY voter-service/pom.xml          voter-service/pom.xml
COPY election-service/pom.xml       election-service/pom.xml
COPY candidate-service/pom.xml      candidate-service/pom.xml
COPY ballot-service/pom.xml         ballot-service/pom.xml
COPY tally-service/pom.xml          tally-service/pom.xml
COPY live-results-service/pom.xml   live-results-service/pom.xml
COPY notification-service/pom.xml   notification-service/pom.xml
COPY audit-service/pom.xml          audit-service/pom.xml

# Skip dependency:go-offline — it resolves Maven's full plugin tree
# (doxia, flexmark, jetty) and drops mid-transfer on flaky networks.
# `package` below downloads exactly what this service needs.
COPY api-gateway/src/ api-gateway/src/
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -Dmaven.wagon.http.retryHandler.count=5 -B -q -pl api-gateway -am -DskipTests package

# ---- runtime stage ----
FROM eclipse-temurin:17-jre-jammy
RUN groupadd -r app && useradd -r -g app app
WORKDIR /app
COPY --from=build /workspace/api-gateway/target/*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
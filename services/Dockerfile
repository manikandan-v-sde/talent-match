FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY services ./services
RUN --mount=type=cache,target=/root/.m2 mvn -B -f services/pom.xml -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-jammy
ARG SERVICE
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --create-home --uid 10001 talentmatch \
    && mkdir -p /data/resumes \
    && chown -R talentmatch:talentmatch /data/resumes
WORKDIR /app
COPY --from=build "/workspace/services/${SERVICE}/target/${SERVICE}-1.0.0-exec.jar" app.jar
USER talentmatch
EXPOSE 8080 8081 8082 8083 8084
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

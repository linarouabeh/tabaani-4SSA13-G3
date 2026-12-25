# ==========================================
# STAGE 1 : Compilation Maven
# ==========================================

FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .

RUN mvn -B dependency:go-offline

COPY src ./src

RUN mvn -B clean package -DskipTests

# ==========================================
# STAGE 2 : Execution Spring Boot
# ==========================================

FROM eclipse-temurin:17-jre

WORKDIR /app

RUN groupadd --system tabaani && \
    useradd --system --gid tabaani tabaani

COPY --from=build --chown=tabaani:tabaani \
    /app/target/lieux-decouverte-service-0.0.1-SNAPSHOT.jar \
    /app/app.jar

USER tabaani

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
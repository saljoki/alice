# syntax=docker/dockerfile:1
# Build from the repository root: docker build --tag alice .

FROM node:22-slim AS web
WORKDIR /alice/web
COPY web/package.json web/package-lock.json ./
RUN npm ci
COPY config /alice/config
COPY web ./
RUN npm run build

FROM eclipse-temurin:25-jdk AS backend
# Without unzip, the Maven wrapper fetches another archive, which doesn't match the pinned checksum.
RUN apt-get update && apt-get install --yes --no-install-recommends unzip && rm -rf /var/lib/apt/lists/*
WORKDIR /alice/backend
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
RUN ./mvnw --batch-mode --no-transfer-progress dependency:go-offline
COPY config /alice/config
COPY --from=web /alice/web/dist /alice/web/dist
COPY backend/src src
# CI has already run the tests on this commit.
RUN ./mvnw --batch-mode --no-transfer-progress package -DskipTests \
    && java -Djarmode=tools -jar target/*.jar extract --layers --launcher --destination layers

FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 alice
WORKDIR /alice
COPY --from=backend /alice/backend/layers/dependencies/ ./
COPY --from=backend /alice/backend/layers/spring-boot-loader/ ./
COPY --from=backend /alice/backend/layers/snapshot-dependencies/ ./
COPY --from=backend /alice/backend/layers/application/ ./
USER 10001
EXPOSE 8080
# Out of memory, Java would go on half broken. It is better to start again.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]

# Étape 1 : Compilation native GraalVM (Java 25)
FROM ghcr.io/graalvm/native-image-community:25-ol9 AS build
WORKDIR /app

COPY pom.xml mvnw .
COPY .mvn .mvn
RUN chmod +x mvnw
# Télécharge les dépendances en cache si possible
RUN ./mvnw dependency:go-offline -B

COPY src ./src
RUN ./mvnw -Pnative native:compile -DskipTests -B

# Étape 2 : Image finale légère pour Render
FROM debian:bookworm-slim
WORKDIR /app

RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates && rm -rf /var/lib/apt/lists/*
RUN useradd -m appuser

COPY --from=build /app/target/demo ./demo
USER appuser

EXPOSE 8080
ENV SERVER_PORT=8080
ENTRYPOINT ["./demo"]
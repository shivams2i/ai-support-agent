# One image with the React app inside the Spring Boot app (one service, one URL).

# Step 1: build the React app
FROM node:22-alpine AS web
WORKDIR /web
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# Step 2: build the Spring Boot jar, with the React files as static content
FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /app
COPY backend/pom.xml .
RUN mvn -q -B dependency:go-offline
COPY backend/src src
COPY --from=web /web/dist src/main/resources/static
RUN mvn -q -B package -DskipTests

# Step 3: small image that only runs the jar
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=api /app/target/support-agent-1.0.0.jar app.jar
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]

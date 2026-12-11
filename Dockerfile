# Stage 1: Build React + Tailwind + shadcn/ui Frontend
FROM node:22-slim AS frontend-builder
WORKDIR /app/frontend
COPY streamflix-frontend/package*.json ./
RUN npm ci
COPY streamflix-frontend/ ./
RUN npm run build

# Stage 2: Build & Run Java 21 + SQLite Backend + Static SPA (glibc for SQLite JDBC)
FROM eclipse-temurin:21-jdk-jammy
WORKDIR /app

COPY streamflix-recommender/src ./src
COPY streamflix-recommender/lib ./lib
COPY streamflix-recommender/data/movies_catalog.json ./data/movies_catalog.json
COPY --from=frontend-builder /app/frontend/dist ./public

RUN mkdir -p build/classes && \
    find src/main/java -name "*.java" > sources.txt && \
    javac -encoding UTF-8 -cp "lib/sqlite-jdbc.jar" -d build/classes @sources.txt && \
    rm sources.txt

EXPOSE 8080
ENV PORT=8080

CMD ["java", "-Dfile.encoding=UTF-8", "-cp", "build/classes:lib/sqlite-jdbc.jar", "com.streamflix.web.StreamFlixWebServer"]

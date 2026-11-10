# Stage 1: build the jar. Tests run in CI; they are skipped here because there is no database.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
# The Maven cache stays out of the image but speeds up later builds
RUN --mount=type=cache,target=/root/.m2 sh ./mvnw -B -DskipTests package

# Stage 2: only the JRE and the jar, so the image stays small
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system app
COPY --from=build /app/target/*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

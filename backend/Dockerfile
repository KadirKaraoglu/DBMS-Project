# 1. aşama: jar üretilir. Testler CI'da çalışır; burada veritabanı olmadığı için atlanır.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
# Maven önbelleği imaja girmez ama sonraki build'leri hızlandırır
RUN --mount=type=cache,target=/root/.m2 sh ./mvnw -B -DskipTests package

# 2. aşama: yalnızca JRE ve jar; imaj küçük kalır
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system app
COPY --from=build /app/target/*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

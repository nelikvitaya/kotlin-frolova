FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
RUN --mount=type=cache,target=/root/.gradle,sharing=locked chmod +x gradlew && ./gradlew :home-service:installDist --no-daemon
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/home-service/build/install/home-service/ ./
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["./bin/home-service"]

FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
RUN --mount=type=cache,target=/root/.gradle,sharing=locked chmod +x gradlew && ./gradlew :history-service:installDist --no-daemon
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/history-service/build/install/history-service/ ./
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["./bin/history-service"]

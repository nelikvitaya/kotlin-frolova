FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
RUN --mount=type=cache,target=/root/.gradle,sharing=locked chmod +x gradlew && ./gradlew :cleaning-service:installDist --no-daemon
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/cleaning-service/build/install/cleaning-service/ ./
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["./bin/cleaning-service"]

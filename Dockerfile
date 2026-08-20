FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY config config
COPY src src
RUN mvn -q verify -Ddependency-check.skip=true
FROM eclipse-temurin:21-jre-alpine
WORKDIR /service
COPY --from=build /build/target/url-shortener-1.0.0.jar app.jar
RUN apk upgrade --no-cache && mkdir data && chown -R 10001:0 /service
USER 10001
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]

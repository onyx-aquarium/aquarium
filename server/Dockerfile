FROM maven:3-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests package
FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache fontconfig && mkdir /data && chown 10001 /data
USER 10001
COPY --from=build /app/target/aquarium.jar /aquarium.jar
ENTRYPOINT ["java","-Djava.awt.headless=true","-jar","/aquarium.jar"]

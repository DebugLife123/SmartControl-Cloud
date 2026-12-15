FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /src
COPY pom.xml .
COPY src/main src/main
RUN mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:17-jre-alpine AS runtime
WORKDIR /app
COPY --from=build /src/target/smartcontrol-backend-*.jar /app/service.jar
USER 10001
ENTRYPOINT ["java","-jar","/app/service.jar"]

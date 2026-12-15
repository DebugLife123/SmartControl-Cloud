FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY backend/target/smartcontrol-service.jar service.jar
USER 10001
ENTRYPOINT ["java","-XX:ActiveProcessorCount=4","-Xmx512m","-jar","/app/service.jar"]

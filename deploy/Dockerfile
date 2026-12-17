FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /work
COPY backend/pom.xml .
COPY backend/src ./src
RUN mvn -B -ntp verify
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /work/target/smart-erp-*.jar app.jar
USER 10001
ENTRYPOINT ["java","-jar","app.jar"]

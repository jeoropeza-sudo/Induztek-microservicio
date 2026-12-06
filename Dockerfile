FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /workspace
COPY . .

ARG SERVICE
RUN mvn -B -pl "${SERVICE}" -am -DskipTests package \
    && cp "${SERVICE}"/target/*.jar /app.jar

FROM eclipse-temurin:21-jre

WORKDIR /app
COPY --from=build /app.jar app.jar

USER 10001:10001

ENTRYPOINT ["java", "-jar", "/app/app.jar"]

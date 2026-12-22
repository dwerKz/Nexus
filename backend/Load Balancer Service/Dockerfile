FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /app

COPY pom.xml .

RUN mvn dependency:go-offline -B

COPY src ./src

RUN mvn clean package -Dmaven.test.skip=true

FROM eclipse-temurin:25-jre

WORKDIR /app

RUN useradd --system --uid 10001 --no-create-home nexus

COPY --from=build --chown=nexus:nexus /app/target/*.jar app.jar

USER nexus

EXPOSE 8086

ENTRYPOINT ["java", "-jar", "app.jar"]

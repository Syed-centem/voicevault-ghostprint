FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -Phf-space -B
COPY src ./src
RUN mvn clean package -Phf-space -DskipTests -B

FROM eclipse-temurin:17-jre-jammy
RUN apt-get update && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /app/target/ghostprint-backend-1.0.0.jar app.jar
EXPOSE 8080
ENV SPRING_PROFILES_ACTIVE=hf
ENTRYPOINT ["java", "-Xmx340m", "-Xss512k", "-XX:+UseSerialGC", "-Djava.awt.headless=true", "-jar", "app.jar"]

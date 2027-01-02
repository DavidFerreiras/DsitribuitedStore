# One image recipe for every service. MODULE is the folder: stock, store, order or payment.
FROM maven:3.9-eclipse-temurin-8 AS build
ARG MODULE
WORKDIR /build
COPY ${MODULE}/pom.xml .
COPY ${MODULE}/src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:8-jre
ARG MODULE
WORKDIR /app
COPY --from=build /build/target/m3saga-${MODULE}-1.0.0.jar app.jar
USER 1000
ENTRYPOINT ["java", "-jar", "app.jar"]

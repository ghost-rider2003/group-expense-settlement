FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY pom.xml mvnw.cmd ./
COPY .mvn .mvn
COPY src src
RUN chmod +x mvnw.cmd || true
RUN apt-get update 2>/dev/null || true
# Use system maven wrapper via java directly to avoid shell dependency
RUN apk add --no-cache maven && mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

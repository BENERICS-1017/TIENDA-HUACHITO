FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B dependency:go-offline
COPY src src
RUN ./mvnw -B -DskipTests package
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /src/target/apistore-0.0.1-SNAPSHOT.jar app.jar
RUN mkdir -p /data/product-images /app/data/product-images && chown -R 10001:10001 /data/product-images /app/data
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]

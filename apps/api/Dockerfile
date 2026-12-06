# The FermApp server image for Render (render.yaml at the root of the project).
# Nothing on the development computer uses it: Start-FermApp.bat runs the server directly.

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/fermapp-api.jar app.jar
# Render's free plan gives 512 MB. Measured with these options: about 415 MB in all under load,
# for about 95 MB of live data in the heap (the classes alone take some 110 MB of metaspace).
ENV JAVA_TOOL_OPTIONS="-Xmx200m -XX:MaxMetaspaceSize=180m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=48m -Xss512k" \
    UPLOAD_DIR=/tmp/uploads
EXPOSE 4000
ENTRYPOINT ["java", "-jar", "app.jar"]

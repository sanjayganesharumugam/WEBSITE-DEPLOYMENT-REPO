# ---- build stage -------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
# pom.xml has no repackage execution, so run spring-boot:repackage explicitly to get a runnable jar
RUN mvn -q -B -DskipTests package spring-boot:repackage

# ---- run stage ---------------------------------------------------------
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 app
COPY --from=build /build/target/restaurant-elegance-1.0.0.jar app.jar
USER app
EXPOSE 8080
# Low-memory defaults so it fits a 512 MB free host; docker-compose can override JAVA_OPTS.
ENV JAVA_OPTS="-Xms64m -Xmx300m -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC -Xss512k"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

FROM eclipse-temurin:21-jre
WORKDIR /app

ARG JAR_FILE=target/*.jar

RUN groupadd -r bizflow && useradd -r -g bizflow bizflow
COPY --chown=bizflow:bizflow ${JAR_FILE} /app/app.jar

USER bizflow
EXPOSE 9090

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]

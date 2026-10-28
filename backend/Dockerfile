FROM eclipse-temurin:21-jre
WORKDIR /app

RUN groupadd -r bizflow && useradd -r -g bizflow bizflow
COPY --chown=bizflow:bizflow target/*.jar /app/app.jar

USER bizflow
EXPOSE 9090

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]

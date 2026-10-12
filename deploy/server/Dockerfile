FROM eclipse-temurin:17-jre
WORKDIR /app
RUN groupadd --gid 10001 rag && useradd --uid 10001 --gid rag --no-create-home rag
COPY --chown=10001:10001 services/app.jar /app/app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

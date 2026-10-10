# ---------- 构建阶段:先单独下载依赖,源码变更时可复用依赖层 ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package -DskipTests

# ---------- 运行阶段:仅保留 JRE 与 jar ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8"
COPY --from=build /build/target/*.jar app.jar
RUN groupadd --gid 10001 rag && useradd --uid 10001 --gid rag --no-create-home rag \
    && mkdir -p /app/uploads && chown -R rag:rag /app
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

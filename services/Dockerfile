# 构建上下文为仓库根:docker build -f services/Dockerfile .
# ---------- 构建阶段:reactor 先构建 api 再构建 services ----------
# 不再单独 go-offline:rag-edu-api 是同一 reactor 的产物,单独解析会去远程仓库找而失败。
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY api api
COPY services/pom.xml services/
COPY services/src services/src
RUN mvn -q -pl services -am package -DskipTests

# ---------- 运行阶段:仅保留 JRE 与 jar ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8"
COPY --from=build /build/services/target/rag-edu-services-*.jar app.jar
RUN groupadd --gid 10001 rag && useradd --uid 10001 --gid rag --no-create-home rag \
    && mkdir -p /app/uploads && chown -R rag:rag /app
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

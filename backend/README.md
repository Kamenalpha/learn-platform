# 后端工程

Java 17 + Maven + Spring Boot。独立构建输出 `target/*.jar`，不编译或打包 Vue 源码。
前端通过 `/api` 访问；MySQL、Redis、Chroma 和嵌入服务由后端连接。

```text
backend/
  pom.xml / Dockerfile
  src/main/java/com/rag/edu/
    RagEduApplication.java       Web 启动入口
    common/ config/              公共设施与配置
    system/ course/ knowledge/ exam/ learning/ community/ news/ project/ admin/
                                各业务域 controller/service/mapper/entity/dto
  src/main/java/com/rag/news/     独立资讯任务启动入口
  src/main/resources/            application*.yml
  src/test/                     与业务域对应的测试
  sql/                          首次建库、幂等升级及 demo/ 演示脚本
  embedding/                    Python ONNX 嵌入服务与最小检查
```

在本目录使用 JDK 17：

```powershell
mvn -o clean test package
mvn spring-boot:run
```

环境变量与基础设施启动见 [根说明](../README.md)。连接服务器数据库时设置 `DB_HOST`、`DB_PORT`、`DB_USER`、`DB_PASSWORD`；浏览器不连接数据库。
生产使用 `prod`，真实环境配置由服务器 `/etc/rag/` 提供，持久数据放 `/srv/rag/`。

嵌入服务使用根目录已有 Python 虚拟环境，从仓库根执行：

```powershell
.venv/Scripts/python.exe backend/embedding/embed_server.py
.venv/Scripts/python.exe backend/embedding/embed_server_check.py
```

本机默认模型在 `deploy/local/.runtime/data/models/bge-small-zh-v1.5`；服务器通过 `EMBED_MODEL_DIR` 指定 `/models`。
每日资讯任务沿用同一个 jar，详见 [部署说明](../docs/部署/资讯定时采集部署.md)。
工程归属见 [工程结构说明](../docs/开发/工程结构说明.md)，修改流程见 [项目规范](../docs/开发/项目规范.md)。

# 通用多学科智能学习平台 (Graduation Project)

**不限定学科、以你自有教材为核心的 AI 备考/自学工作台**:任何人不登录也可浏览**公开课程**与**每日知识资讯**;登录后可上传自己的教材并自主分类,定制 AI 助手学习,制定学习计划,在社区交流,做模拟测试(自动出题 + AI 评分),并用 AI 辅助完成课程设计项目——形成"学-练-测-交流-做项目"的完整学习闭环。核心引擎为 **RAG + 大模型**,回答带**可溯源引用**。

> 技术架构:后端 Spring Boot + Spring AI,前端 Vue3 + Element Plus(响应式,PC/移动一套代码),数据库 MySQL + Chroma(向量) + Redis。

**版权说明**:平台公开内容来源于①用户上传并自主公开,②系统每日 9:00 自动抓取的公开资讯(RSS/Atom)。所有内容均标明来源与作者,版权归原作者所有,仅作学习交流;**如若侵权,可联系平台管理员删除**。

## 一、技术栈

| 层级 | 选型 |
|------|------|
| 后端框架 | Spring Boot 3.5.x (Java 17) |
| AI 编排 | Spring AI 1.1.8(OpenAI 兼容接 DeepSeek / 通义千问) |
| 数据库 | MySQL 8.0 + MyBatis-Plus(业务库 `learn_platform`) |
| 向量数据库 | Chroma(语义检索,集合 `learn_platform_knowledge`) |
| 缓存 | Redis 7(按用户+会话隔离的对话上下文、图谱缓存、RAG 运行时配置) |
| 文档解析 | Apache PDFBox + Apache POI + **PaddleOCR**(扫描件) |
| 生成大模型 | DeepSeek `deepseek-chat` 或通义 `qwen-plus` |
| 嵌入模型 | `BAAI/bge-small-zh-v1.5`：本地 ONNX 或兼容云端服务 |
| 前端 | Vue 3 + Vite + Element Plus + Pinia + ECharts |
| 约束规范 | 见 `docs/开发/项目规范.md`(修改/提交流程、分支管理、提交规范) |

## 二、功能模块

**用户端**
- **公开内容(游客可用,无需登录)**:「公开资源」浏览用户上传并公开的课程/教材(含试读),**公开需管理员审核通过后展示**;「知识资讯」由系统**每天早上 9:00** 自动抓取公开资讯源(RSS/Atom,默认知乎日报/Solidot/少数派/36氪/阮一峰博客,可用 `NEWS_RSS_FEEDS` 覆盖)入库并**强制标注来源**,管理员可手动触发抓取。个人知识库、AI 问答等个性化功能登录后可用。
- **我的知识库**:学科→课程→章节→知识点 四级分类(用户自建)+ 资料上传(PDF/Word/PPT/TXT,扫描件自动 OCR)、解析、分块、向量入库、预览/重解析/删除;资源可见性(私有/公开/分享),设为公开即提交审核,可在列表查看审核状态(待审核/公开/未通过)。
- **AI 助手**:可创建多个助手,每个绑定课程库(知识隔离),可配置系统提示词、回答风格、上下文轮数和引用开关;自定义提示词只作为教学/表达偏好,不能覆盖知识库限定与防编造规则。生成模型由部署级 `LLM_*` 环境变量统一配置,暂不支持按助手切换。
- **学习计划**:目标→阶段→任务(可关联课程/章节/知识点),完成打卡、连续天数、提醒;完成任务自动打卡。
- **社区**:帖子/文章 + 问答(提问→回答→采纳最佳答案),评论/点赞,可挂课程/知识点;内容可举报/审核。
- **出题模拟**:依据 **教材块 / 样卷** 两种出处自动出题;题型=单选/多选/判断/填空/简答,题量难度可调;正式考试由服务端记录真实起止时间并执行限时,开考/交卷前接口不返回答案,重复交卷由原子状态更新阻止;**客观题自动判分 + 主观题 AI 评分**(附评语),错题自动入**错题本**。
- **项目辅导**:AI 全流程陪跑——需求拆解→技术方案→任务清单→阶段计划→报告/文档框架,产出沉淀为项目档案。
- **学习画像**:学习时长、今日学习、连续打卡、提问/练习/错题/计划/资料统计,弱项知识点分析。

**管理端(管理员)**:用户管理、**内容审核**(公开课程/教材申请的通过与驳回)、RAG 检索参数(阈值/Top-K/分块)、数据看板与监控(含 **AI 用量/配额**)、资讯手动抓取。AI 助手模板、按助手模型/温度切换尚未实现。

## 三、目录结构

```
RAG/
├── pom.xml                   # 根聚合工程：管理 api、services 两个 Maven 模块与依赖版本
├── clientview/               # 前端（客户端视图）：npm/Vite 工程 → dist
│   └── src/                  # views/components、按业务域分组的 api、router/store、动效
├── api/                      # 契约层（Maven 模块 rag-edu-api → jar）
│   └── src/main/java/com/rag/edu/
│       ├── common/           # Result 统一返回体、BizException、LoginUser
│       └── <业务域>/entity/ dto/   # 实体与请求/响应 DTO
├── services/                 # 服务层（Maven 模块 rag-edu-services → 可执行 jar），依赖 api
│   ├── pom.xml / Dockerfile
│   ├── src/main/java/com/rag/edu/
│   │   ├── common/ config/   # 认证拦截、异常处理、JWT 等公共设施与配置
│   │   └── system/ course/ knowledge/ exam/ learning/ community/ news/ project/ admin/
│   │                         # 各业务域内部 controller/service/mapper
│   ├── src/test/             # 同业务域组织的后端测试
│   ├── sql/                  # 建库、升级及演示 SQL（新库35表）
│   └── embedding/            # ONNX 嵌入服务、依赖与检查
├── deploy/                   # 环境与运维入口
│   ├── local/                # 本机 Compose；.runtime/ 数据和工具不入库
│   └── server/               # 服务器 Compose、Nginx、timer、配置模板
├── scripts/                  # dev/ 联调、release/ 检查与发布
├── experiments/              # evaluation/ 基准、rag-python/ 对照、materials/ 本机样例
├── docs/                     # 开发/、设计/、部署/、优化/、评估/
├── deliverables/             # 内部报告、日志和版本产物，不入库
├── .env.example              # 本机配置模板，真实 .env 不入库
└── docker-compose.yml        # 本机联调入口
```

同一 Git 仓库按 clientview（前端）/ api（契约）/ services（服务）三层组织；依赖方向 services → api，
前端只通过 HTTP `/api` 调用 services，数据库由 services 访问。
工程归属与 URP/IASP 对照见 [工程结构说明](docs/开发/工程结构说明.md)，
各自启动与构建见 [服务层说明](services/README.md)、[契约层说明](api/README.md)、[前端说明](clientview/README.md)。

## 四、快速开始

### 方式 A:Docker 本机环境
> 前置:安装 [Docker Desktop](https://www.docker.com/products/docker-desktop/) 并保持运行。

```bash
# 1) 准备配置(Windows 用 copy,macOS/Linux 用 cp)
cp .env.example .env
#    编辑 .env,填入 LLM_API_KEY 与 EMBED_API_KEY(服务商见下表)
#    默认 prod：设置随机 JWT_SECRET(>=32字符)以及首次管理员 BOOTSTRAP_ADMIN_USERNAME/PASSWORD
# 2) 一键构建并启动 MySQL + Redis + Chroma + 后端
#    MySQL 数据卷为空时会自动按序执行 services/sql/*.sql 完成建库建表
docker compose up -d --build
# 3) 启动前端
cd clientview && npm install && npm run dev    # http://localhost:5174
```

- 后端地址 `http://localhost:8080`。生产空库仅创建配置指定的管理员；密码至少12字符且 UTF-8 不超过72字节。已有用户不会被重置。`dev` 环境才初始化 `admin/admin123` 与 `student/123456` 演示账号。
- 常用命令:`docker compose logs -f backend` 查看后端日志;`docker compose down` 停止(数据保留在命名卷,删卷需 `docker compose down -v`)。
- 安全默认:`docker compose` 默认以 `prod` profile 启动(启用 JWT 弱密钥启动拦截、关闭 SQL 打印);因此 `.env` 中必须设置非默认的强 `JWT_SECRET`,否则后端会拒绝启动。本地开发如需 `dev`,在 `.env` 中设置 `SPRING_PROFILES_ACTIVE=dev`。
- 说明:首次建库会执行全部 `services/sql/*.sql`,其中旧版 `init.sql` 会多建一个不使用的 `rag_edu` 库,可忽略。
- **使用本机嵌入服务(localhost:9100)的用户注意**:容器内 `localhost` 指容器自身,需在 `.env` 中设置 `EMBED_BASE_URL=http://host.docker.internal:9100` 并先在宿主机启动该服务(`.venv/Scripts/python.exe services/embedding/embed_server.py`);使用云端 SiliconFlow 嵌入则无需此设置。

### 方式 B:手动部署(本机开发调试)

### 0. 准备 AI 配置
| 用途 | 默认服务商 | 环境变量 |
|------|-----------|---------|
| 生成大模型 | DeepSeek | `LLM_API_KEY` |
| 中文嵌入模型 | 兼容云服务或已有本地 ONNX 服务 | `EMBED_BASE_URL` / `EMBED_API_KEY` |

本地嵌入把教材转换为检索向量，不负责生成回答。使用 `services/embedding/embed_server.py` 时填本地地址和非空占位 Key；云端嵌入 Key 由对应嵌入服务商提供，与生成模型 Key 分开。服务器方案复用 ONNX 模型，见下方部署说明。

### 1. 建库(MySQL)
```bash
mysql -u root -p < services/sql/init_learning.sql   # 新库 learn_platform(已含资讯正文列与 ngram 全文索引,单脚本即可)
```
> 本机 MySQL 密码若与默认不同,请设置 `DB_PASSWORD`。老库按需执行 `services/sql/upgrade_*.sql` 增量升级(均幂等,可重复执行)。

### 2. 启动依赖
方式 A(推荐,已内置脚本):`powershell -ExecutionPolicy Bypass -File scripts\dev\start-infra.ps1` 启动 MySQL 服务 + venv 版 Chroma。

方式 B(Docker):`docker compose up -d mysql redis chroma` 只启动依赖容器(需 Docker Desktop)。

> 依赖清单:
> - **MySQL**(3306):服务 `mysql8046`,库 `learn_platform`(需先建库)。
> - **Chroma**(8000):本项目用 Python 虚拟环境 `.venv` 安装 `chromadb` 并运行(见 `scripts/dev/start-infra.ps1`);数据在 `deploy/local/.runtime/data/chroma`。
> - **Redis**(6379):运行时依赖(对话上下文/图谱缓存/RAG 配置)。对话历史键按 `userId + sessionId` 隔离。本机已装**项目便携版** `deploy/local/.runtime/tools/redis`(5.0.14,配置 `deploy/local/.runtime/tools/redis/redis.conf`),`scripts/dev/start-infra.ps1` 会自动启动;也可自装 Memurai 或 WSL redis。
> - **API Key**:设置 `LLM_API_KEY` / `EMBED_API_KEY`(AI 调用必需)。

### 3. 启动后端
```bash
# 在仓库根目录执行(多模块:先构建 api 再构建 services)
# 本机默认 JDK 为 8 时需指向 JDK 17:
$env:JAVA_HOME = "E:\JDK\jdk-17.0.12"
$env:DB_PASSWORD = "你的MySQL密码"     # 若与本机不同
$env:LLM_API_KEY = "sk-xxx"
$env:EMBED_API_KEY = "sk-xxx"
mvn -o -pl services -am package -DskipTests
java -jar services/target/rag-edu-services-0.0.1-SNAPSHOT.jar
```
IDEA 中直接打开根 `pom.xml`，运行 `services` 模块的 `RagEduApplication` 即可。
启动后：`http://localhost:8080`。本机默认 `dev` 才创建演示账号；生产初始化遵循上面的管理员配置。

### 4. 启动前端
```bash
cd clientview
npm install
npm run dev    # http://localhost:5174,/api 自动代理到 8080
```
> 无后端时可用 `npm run dev:mock` 走内置 mock 数据预览页面(演示/截图)。

### 5. 验收流程
1. `admin` 或 `student` 登录 → 「我的知识库」确认学科示例(计算机类/数学类/语言类)。
2. 「我的知识库」新建课程 → 上传 PDF 教材,查看解析状态与分块预览。
3. 新建「AI 助手」绑定该课程 → 提问,查看带 [1][2] 引用的回答。
4. 「学习计划」建计划 + 任务,完成打卡。
5. 「出题模拟」选出处生成题目 → 模拟考试 → 查看 AI 评分与解析/错题本。
6. 「项目辅导」输入项目题目 → 查看 AI 拆解方案。
7. 「社区」发帖(发帖后进入待审核,本人可见、他人不可见)→ 切换 admin 账号在「内容审核 → 社区帖子」通过 → 切回普通账号确认帖子对他可见。
8. 管理端:数据看板、内容审核(课程/教材/社区帖)、RAG 检索参数。

### 答辩演示数据准备(可选,手动执行一次)

> 社区/问答里的演示帖子**不会自动出现**:`services/sql/demo/demo_seed.sql` 位于子目录,MySQL 入口脚本不会执行它(这是刻意设计,避免把演示数据写进生产库)。请在演示前**手动执行一次**下面这条命令。前置条件:后端已成功启动过一次(已自动创建 `admin` / `student` 账号)。

```bash
# Docker 部署(容器名 rag-mysql;root 密码取自 .env 的 DB_PASSWORD,默认 root123456):
docker exec -i rag-mysql mysql -uroot -proot123456 < services/sql/demo/demo_seed.sql

# 本机 MySQL(非 Docker)等价命令:
mysql -u root -p < services/sql/demo/demo_seed.sql
```

- 脚本自带 `USE learn_platform;`,并内置幂等守卫:重复执行不会产生重复帖子/回答/评论;若账号尚未创建则整体空操作(不新建任何用户)。
- **公共教材**:脚本刻意不预置 `resource` 行(纯 SQL 造出的行 `file_url` 指向真实上传目录内的文件,点开会 404)。请在「我的知识库」上传一份 `experiments/materials/` 下的 PDF,并把可见性设为**公开**,再走一遍「管理员审核通过」流程——顺带演示了审核链路。

## 五、常用环境变量

| 变量 | 默认 | 说明 |
|------|------|------|
| `DB_HOST` / `DB_PORT` / `DB_NAME` | localhost / 3306 / learn_platform | 数据库；服务器应用使用独立业务账号 |
| `DB_USER` / `DB_PASSWORD` | root / root123456 | 数据库账号 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | localhost / 6379 / 空 | Redis |
| `BOOTSTRAP_ADMIN_USERNAME` / `BOOTSTRAP_ADMIN_PASSWORD` | 无 | 生产空库必填，只初始化一名管理员 |
| `RAG_UPLOAD_DIR` | ./uploads | 教材持久目录，与发布版本分开 |
| `CHROMA_HOST` / `CHROMA_PORT` | http://localhost / 8000 | 向量库 |
| `LLM_BASE_URL` / `LLM_MODEL` | api.deepseek.com / deepseek-chat | 生成模型 |
| `EMBED_BASE_URL` / `EMBED_MODEL` | api.siliconflow.cn / BAAI/bge-small-zh-v1.5 | 嵌入模型 |
| `OCR_BASE_URL` | (空) | OCR 服务(PaddleOCR),扫描件解析用 |
| `RERANK_API_KEY` | (空) | 重排模型 Key,为空则关闭重排(可复用 EMBED_API_KEY) |
| `JWT_SECRET` | (内置默认值) | JWT 签名密钥,**对外部署必改**(随机字符串 ≥32 字符,如 `openssl rand -base64 32`;更换后所有已登录用户失效);`prod` 下仍为默认值将导致启动失败 |
| `SPRING_PROFILES_ACTIVE` | `prod`(Docker 部署)/ `dev`(本机启动) | 运行 profile;`docker compose` 默认以 `prod` 启动(启用 JWT 默认密钥启动拦截、关闭 SQL 打印),本机手动启动默认 `dev`。本地开发走 Docker 时如需 `dev`,在 `.env` 中覆盖为 `dev`(见「设计与安全取舍说明」) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:5174` | 允许跨域的前端来源(逗号分隔),**对外部署改为可信域名白名单**,勿用 `*` |
| `QUOTA_ENABLED` / `QUOTA_*_LIMIT` | true / 见 application.yml | 每月每用户 AI 用量配额(0=不限;管理员不受限) |
| `NEWS_FETCH_CRON` | `0 0 9 * * ?` | 知识资讯定时抓取(默认每天早上 9:00) |
| `NEWS_RSS_FEEDS` | (见 application.yml) | 资讯源列表,每项 `来源名\|分类\|RSS地址`,逗号分隔 |

## 六、RAG 核心链路
1. 文档摄入解析(PDF/Word/PPT/TXT,扫描件走 OCR,保留页码)。2. 递归字符分块。3. 向量化嵌入。4. 写入 Chroma。5. **混合检索**(Chroma 向量 + MySQL ngram 关键词双路召回,**关键词路依赖 doc_chunk 全文索引:新库 `init_learning.sql` 已建,老库需执行 `services/sql/upgrade_fulltext_index.sql`**,未建索引自动降级为仅向量)RRF 融合,可选 **BGE-Reranker 重排**(管理端开关,需显式配置 `RERANK_API_KEY`,可复用与嵌入相同的 Key;未配置时重排不生效,管理端会显示实际状态)。6. 大模型生成带引用回答。后续统一入 `doc_chunk`/`qa_record`;管理端「检索测试」页可查看各阶段召回明细。

> 该链路不仅用于问答,也支撑"AI 助手限定课程检索"与"出题模拟"(从教材/样卷生成题目)。

问答可靠性：没有检索到有效正文时直接返回“知识库中暂无相关内容”，保留问答记录但不调用生成模型、不增加问答用量。模型返回空内容按失败处理；流式中断不保存部分回答。问答记录成功落库后才更新对话缓存。关闭引用展示仍使用检索正文；有资料但不足以回答时，模型拒答会清除引用，实际成功调用仍计入用量。入口原有配额检查保持生效。

## 七、常见问题
- **后端启动连接 Chroma 失败** → 先 `docker compose up -d`,确认 8000 可用。
- **换嵌入模型维度不匹配** → 删除旧 Collection 或对全部课程重建向量。
- **扫描件解析为空** → 需配置 `OCR_BASE_URL`(PaddleOCR 服务);不配则 OCR 关闭。
- **登录不上** → 先确认后端启动、`learn_platform` 已建库、`DB_PASSWORD` 正确。

## 八、设计与安全取舍说明(有意为之,非缺陷)
- **未登录可读部分公开内容**:`/api/public/**` 提供公开课程/教材的有限试读(8 块,不含原文件下载),登录后解锁个性化知识库等完整功能——公开试读属于产品定位,非越权。
- **`?token=` URL 传参**:为 PDF 在线预览(浏览器内建查看器无法携带自定义请求头)保留的认证方式,代价是 token 可能进入访问日志/浏览器历史;仅预览类接口支持,主链路仍用 Header。
- **主观题评分故障保留原作答**：失败分数为 NULL，不回流错题与复习；考试结果页可只重评未完成题。评分持久化与复习回流在短事务内，模型请求在事务外；升级旧库执行 `services/sql/upgrade_audit_recovery.sql`。
- **AI 配额仍是软限制**：现有 Redis 检查/成功后计数未实现额度预留，故障与并发下不能保证账单硬上限。变式生成已接入相同检查；服务商的消费上限需单独设置。
- **JWT 密钥默认值与 prod 启动拦截**:仓库内置默认值保证本机零配置可跑;**`prod` 环境下若 `JWT_SECRET` 仍为默认/空/弱密钥(长度 <32),后端启动即失败(fail-fast)**,强制对外部署先设置强密钥(见「常用环境变量」),更换后所有已登录用户失效。
- **CORS 来源白名单**:跨域来源由 `CORS_ALLOWED_ORIGINS` 配置(默认仅本机开发地址),不再全开 `*`;对外部署须改为可信前端域名,缩小 `token` 泄露后的被滥用面。
- **SQL 日志按环境隔离**:`dev` 环境打印 SQL(便于论文截图与本地调试);`prod`/非 dev 环境 MyBatis 默认静默,避免业务数据写入日志。
- **SQL 建库脚本幂等**:`services/sql/upgrade_*.sql` 均带 information_schema 守卫可重复执行;新库仅需 `init_learning.sql`(已含资讯正文列与 ngram 全文索引)。

## 九、服务器发布

前端构建为独立 `dist`，后端发布为 Java `jar`；Nginx 托管前端并将同源 `/api` 转发给后端。MySQL、Redis、Chroma、嵌入服务只在 Compose 内网开放，数据库数据、上传教材和模型保存在 `/srv/rag`，密钥保存于 `/etc/rag/server.env`。源码发布目录与持久数据分开。

先完成后端 `mvn test package` 和前端 `npm ci && npm test && npm run build`，再运行 `scripts/release/package.ps1 -Version <版本>`；发布包含 SHA256 校验文件，不包含密钥与模型。模型 `onnx/model.onnx` 和 `tokenizer.json` 单独复制到 `/srv/rag/models/bge-small-zh-v1.5/`，上传目录交给 UID 10001。按 `deploy/server/server.env.example` 创建生产配置后，在发布目录运行 `bash deploy/server/start.sh`。

服务器默认仅监听 `127.0.0.1:8088`，无域名时通过 SSH 隧道访问：`ssh -N -L 127.0.0.1:8088:127.0.0.1:8088 <用户>@<服务器>`，浏览器打开 `http://127.0.0.1:8088`。这个方式只需已有 SSH 安全组规则。若改为公网访问，再配置入口地址、安全组及 TLS；数据库端口不对公网开放。生产升级先备份 MySQL/上传目录，再执行对应幂等增量脚本；替换镜像或回退代码不会自动回退数据库。

详细整改、接口兼容变化及剩余边界见 [审查整改与部署约束](docs/部署/审查整改与部署约束.md)。CI 分别验证后端与前端，实际构建结果以本次验证记录为准。

只需先上线每日资讯时，可使用同一 jar 的一次性 worker 和服务器 systemd timer，仅运行 MySQL，不依赖 AI Key；安装、验收与完整平台共存规则见 [资讯定时采集部署](docs/部署/资讯定时采集部署.md)。最新分阶段优化路线见 [项目优化实施方案](docs/优化/项目优化实施方案-20261010.md)。

## 十、后续可扩展(论文展望)
移动端 Vant 组件强化、多模态(图片/视频)检索、语音提问、引用点击跳转 PDF 原文高亮(PDF.js 二期)。

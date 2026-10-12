# 契约层工程（api）

根 `pom.xml` 的子模块 `rag-edu-api`，被 [`services`](../services/README.md) 依赖。只放跨层共享的"契约"，不放业务逻辑：

```text
api/src/main/java/com/rag/edu/
  common/                Result 统一返回体、BizException 业务异常、LoginUser 登录用户
  system/ course/ knowledge/ exam/ learning/ community/ news/ project/
    entity/              MyBatis-Plus 表实体（@TableName/@TableId）
    dto/                 请求/响应 DTO（含 jakarta.validation 约束）
```

依赖只允许 `mybatis-plus-annotation`、`jakarta.validation-api` 与 Lombok；
不得引入 Spring Web、MyBatis 运行时或引用 services 中的类，`scripts/release/check_layout.py` 会检查。
包名与原单体保持一致（`com.rag.edu.<域>.entity|dto`），services 侧代码无需改 import。

在仓库根目录构建：`mvn -o test package`。

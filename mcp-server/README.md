# mcp-platform · MCP 能力治理平台后端

基于 Spring Boot 3.3 + Spring AI 1.1 的能力治理服务：把企业内部能力包装成 MCP 工具，并提供后台管理、RBAC、审计与限流。后台管理面（`/api/**`）与 MCP 服务面（`/mcp`）在同一进程、共用一套 RBAC 与能力注册中心。

配套前端：[`../mcp-web`](../mcp-web/README.md)。

## 技术栈

| 能力 | 选型 |
| --- | --- |
| 运行时 | Java 17 / Spring Boot 3.3.0 |
| MCP 服务端 | Spring AI 1.1.0（streamable HTTP，WebMvc 传输） |
| 持久化 | 原生 MyBatis 3.0.3 + MySQL 8 + Flyway 迁移 |
| 缓存 / 广播 | Spring Data Redis（限流、多实例能力变更广播） |
| 对象存储 | AWS SDK for S3（Skill / Resource 文件，本地用 MinIO） |
| SQL 安全 | JSQLParser 4.9（只读 AST 校验） |
| HTTP 客户端 | OkHttp 4.12（DSL 的 http 步骤） |
| 工具 / 安全 | Hutool 5.8（JWT/AES/JSON）、spring-security-crypto（BCrypt） |

## 快速开始

前置：JDK 17、Maven、MySQL 8、Redis。首次启动前先建库 `mcp_platform`（空库即可），Flyway 会自动建表并写入初始数据。

在 `mcp-server` 目录下执行：

```powershell
# 开发模式（必须带 local profile，否则密钥类参数缺失会快速失败）
mvn spring-boot:run "-Dspring-boot.run.profiles=local"

# 打包与运行
mvn clean package
java -jar target/mcp-platform.jar --spring.profiles.active=local
```

本地默认数据连接（`application.yml`，按需改成自己的环境）：MySQL `<mysql-host>:3306/mcp_platform`、Redis `<redis-host>:6379`、S3 `http://localhost:9000`。默认管理员 `admin / admin123`。

启动时会自动完成：Flyway 迁移 → RBAC 权限点同步（代码为唯一事实源）→ MCP 内置工具注册 → 动态能力注册。

## 模块结构

| 包 | 职责 |
| --- | --- |
| `common` | 统一响应信封、全局异常、traceId 过滤器、健康检查 |
| `rbac` | 用户 / 角色 / 权限点、登录鉴权（`/api/auth` 等） |
| `security` | JWT 签发校验、后台拦截器、权限路径映射 |
| `capability` | 能力主表 CRUD、生命周期与可见性 |
| `token` | MCP 访问 Token 的创建与校验（库中只存 sha256） |
| `requestconfig` | HTTP 请求配置（DSL `http` 步骤唯一来源）、出站地址 SSRF 防护 |
| `datasource` | 外部只读数据源、连接池、只读 SQL 执行器 |
| `runtime` | JSON DSL 执行引擎、Prompt 渲染 |
| `mcp` | MCP 网关、能力注册中心、Token 校验、适配配置 |
| `builtin` | 内置能力（代码注册，不可编辑） |
| `community` | 能力广场与点赞 |
| `audit` | 调用审计日志（后台操作与 MCP 调用共表，`phase` 区分） |
| `ratelimit` | 基于 Redis 的限流（Token 级 + 能力级） |
| `storage` | S3 对象存储封装 |
| `me` | 个人中心：我的 Token、创作空间文件上传 |

## 接口一览

| 前缀 | 说明 |
| --- | --- |
| `POST /api/auth/login` | 后台登录，返回 JWT |
| `/api/users`、`/api/roles`、`/api/permissions` | RBAC 管理 |
| `/api/capabilities` | 能力管理（改 / 删有生命周期约束） |
| `/api/datasources` | 外部只读数据源 |
| `/api/request-configs` | HTTP 请求配置（含 `/trial` 试调） |
| `/api/tokens` | MCP 访问 Token |
| `/api/community` | 能力广场、点赞 |
| `/api/audits` | 审计查询（含 CSV 导出） |
| `/api/me`、`/api/me/studio/**` | 个人中心与创作空间 |
| `/api/health` | 健康检查（探测 MySQL / Redis / S3，任一不可用返回 503） |
| `/mcp` | MCP 服务端点（streamable HTTP，`Authorization: Bearer <Token>`） |

## 能力模型

四类能力共表 `mcp_capability`，差异放在 `definition` JSON：

| 类型 | definition 结构 |
| --- | --- |
| `TOOL` | `{ inputSchema, dsl?, builtin? }` |
| `PROMPT` | `{ template, argumentsSchema? }` |
| `RESOURCE` | `{ mimeType, contentText?, objectKey? }` |
| `SKILL` | `{ objectKey }` |

- `lifecycle`：`DRAFT` → `PUBLISHED` → `OFFLINE`。能力 `DELETE` 前必须先下线；已发布能力不可编辑；`BUILTIN` 能力不可改删。
- `visibility`：`PRIVATE`（仅自己）/ `PUBLIC`（进能力广场）。
- 授权链路：角色 → 能力（上限）→ Token 勾选的能力子集，Token 可用能力 = 两者交集。
- 请求配置 `headers` 读出恒为 `******`，原样回传表示沿用。

## DSL 执行引擎

动态工具用固定 JSON DSL 描述执行流程，**无沙箱、无反射**，按 `steps` 顺序执行，最后把 `output` 指向的结果序列化为 JSON 文本返回。

步骤类型：`http | sql | template | pick`。

```json
{
  "dslVersion": 1,
  "steps": [
    { "id": "h1", "type": "http", "requestId": "order_query", "params": { "id": "${input.orderId}" } },
    { "id": "s1", "type": "sql", "datasourceKey": "biz_ro",
      "sql": "select * from orders where user_id = #{h1.data.rows[0].id}" },
    { "id": "p1", "type": "pick", "from": "s1", "path": "rows[0]" },
    { "id": "t1", "type": "template", "text": "订单：${p1.orderNo}" }
  ],
  "output": "t1"
}
```

- 变量引用 `${input.x}` / `${stepId.x}`；SQL 里用 `#{expr}`，一律换成预编译占位 `?`，杜绝拼接注入。
- 只允许引用**前序**步骤；`output` 必须指向某个步骤 id。
- `http` 步骤只能引用已发布的请求配置，不能内联 URL；出站地址经 `OutboundUrlGuard` 做 SSRF 校验（拒绝内网 / 本机 / 链路本地地址）。
- `sql` 步骤必须是单条只读 `SELECT`（AST 校验），行数与超时受配置上限约束。
- `pick` 路径语法 `a.b[0].c`，任一层为空 / 越界返回 `null`，不报错。

## 关键设计

- **权限点是唯一事实源**：权限点定义在代码常量里，启动时幂等同步进库；迁移脚本只放"服务能启动"的最小数据（内置 ADMIN 角色 + 管理员账号）。
- **Token 只存哈希**：`mcp_user_token` 存 sha256，明文仅在创建响应里返回一次。
- **多实例**：能力变更、数据源变更通过 Redis 频道广播，其他实例监听后刷新注册中心。
- **限流**：基于 Redis，Token 级默认值与能力级默认值可分别配置。
- **审计脱敏**：`mcp_audit_log` 的请求参数与响应摘要均脱敏截断，后台操作与 MCP 调用用 `phase` 区分。

## 配置项

关键配置在 `src/main/resources/application.yml`：

| 配置 | 说明 |
| --- | --- |
| `server.port` | 服务端口，默认 8080 |
| `spring.ai.mcp.server.*` | MCP 服务名、版本、传输协议（`STREAMABLE`）、能力变更通知 |
| `mcp.platform.jwt.*` | 后台 JWT 密钥与有效期 |
| `mcp.platform.storage.s3.*` | 对象存储连接与桶名 |
| `mcp.platform.external-datasource.secret` | 数据源密码 AES-GCM 加密密钥 |
| `mcp.platform.dsl.*` | DSL 总超时、SQL 默认/最大行数 |
| `mcp.platform.rate-limit.*` | 默认限流阈值 |
| `mcp.platform.cors.allowed-origins` | 允许跨域的前端源，留空不放行 |

> `application-local.yml` 里的明文密钥**仅限本机**，不要用于任何共享或生产环境。

## 构建与测试

```powershell
mvn clean test      # 单元测试
mvn clean package   # 打包，产物 target/mcp-platform.jar
```

测试覆盖 DSL 引擎、只读 SQL 校验、出站地址 SSRF 校验、JWT、权限路径映射等关键逻辑。

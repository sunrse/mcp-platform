# MCP 能力治理平台

## 项目介绍

企业内部有大量 HTTP 接口和只读数据库，AI 客户端（Claude、Cursor 等）却用不上——它们只认 MCP（Model Context Protocol）协议。本平台把这批散落的能力**注册、编排、授权、监控**起来，统一以标准 MCP 服务对外提供。

平台有两个核心机制：

- **MCP 适配器**：一层薄适配，接管 `/mcp` 路由，把内部统一的能力模型实时翻译成 MCP 协议元素（Tool / Prompt / Resource），对外就是一个标准 MCP Server。
- **动态工具**：用户用 JSON DSL 描述执行流程，发布即在**运行时注册**为 MCP 工具，无需改代码、无需重启；调用时交由 DSL 引擎执行。

后台管理面（`/api/**`）与 MCP 服务面（`/mcp`）同进程、共用一套 RBAC 与能力注册中心，全程可审计、可限流。

```mermaid
graph LR
  A[AI 客户端<br/>Claude / Cursor] -->|Bearer Token /mcp| B[mcp-server]
  U[管理员浏览器] --> C[mcp-web]
  C -->|/api| B
  B --> D[(MySQL)]
  B --> E[(Redis)]
  B --> F[S3 / MinIO]
  B -->|http 步骤| G[业务接口]
  B -->|sql 步骤| H[外部只读库]
```

## 能做什么

- **能力治理**：把 HTTP 接口、只读 SQL、Prompt、文件资源注册成四类 MCP 能力（Tool / Prompt / Resource / Skill），支持「草稿 → 发布 → 下线」生命周期与「公开 / 私有」可见性。
- **动态工具**：用 JSON DSL 把 `http`、`sql`、`template`、`pick` 步骤串成复合工具，发布即运行时注册，不改代码、不重启；SQL 预编译防注入，出站防 SSRF。
- **MCP 适配器**：接管 `/mcp` 路由，把内部能力模型翻译成 MCP 协议元素，对外提供标准 MCP 端点（streamable HTTP），AI 客户端凭 Token 接入。
- **权限与安全**：RBAC 权限模型、角色与 Token 双向收口（Token 可用能力取交集）；Token 入库只存哈希，限流基于 Redis，出站防 SSRF。
- **审计**：后台操作与 MCP 调用统一记录，参数脱敏，支持查询与导出。
- **能力广场**：公开能力供团队浏览、检索与点赞。
- **多实例**：能力与数据源变更通过 Redis 广播，多节点实时同步。
- **数据源扩展**：外部数据源驱动目前**固定为 MySQL**（`com.mysql.cj.jdbc.Driver`），如需接入其他数据库，可自行改造为按连接信息动态选择驱动。

## 技术栈

| 层 | 选型 |
| --- | --- |
| 后端 | Java 17 / Spring Boot 3.3 / Spring AI 1.1（MCP 服务端） |
| 前端 | Vue 3 / TypeScript / Element Plus / Vite |
| 存储 | MySQL 8 / Redis / S3（MinIO） |
| 关键库 | MyBatis、Flyway、JSQLParser、OkHttp、Hutool |

## 文档

- 后端设计、接口、能力模型与 DSL：[mcp-server/README.md](./mcp-server/README.md)
- 前端页面、路由与后端契约：[mcp-web/README.md](./mcp-web/README.md)

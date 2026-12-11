# mcp-web · MCP 能力治理平台前端

配套 [`../mcp-server`](../mcp-server/README.md)（Spring Boot 3.3 + Spring AI MCP）的管理端。Vue 3 + TypeScript + Element Plus，三套外壳：社区、创作空间、管理后台。

## 技术栈

| 能力 | 选型 |
| --- | --- |
| 框架 | Vue 3.5（`<script setup>`）+ TypeScript |
| 构建 | Vite 6 |
| UI | Element Plus 2.9（含 `@element-plus/icons-vue`） |
| 状态 | Pinia |
| 路由 | Vue Router 4 |
| 请求 | Axios |
| 时间 | Day.js |

## 运行

在 `mcp-web` 目录下执行：

```powershell
npm install
npm run dev      # http://localhost:5173
npm run build    # vue-tsc 类型检查 + 生产构建
npm run typecheck
```

开发期通过 Vite proxy 访问后端 `http://localhost:8080`（`/api` 前缀）。后端默认拒绝跨域，**必须走代理，不要改成直连**。

后端启动方式（需 JDK 17）见 [`../mcp-server/README.md`](../mcp-server/README.md)。默认管理员 `admin / admin123`（来自 V2 迁移脚本）。

## 三套外壳与路由

| 外壳 | 路由 | 说明 |
| --- | --- | --- |
| 社区 `share` | `/`、`/community/:type`、`/me/mcp`、`/me/tokens` | 公开能力浏览、点赞、查看定义；配置自己的 Token |
| 创作空间 `studio` | `/studio`、`/studio/:type`、`/studio/:type/new`、`/studio/:type/:id` | 创建 / 编辑 / 发布 / 下线自己的能力 |
| 管理后台 `admin` | `/admin/dashboard`、`users`、`roles`、`capabilities`、`datasources`、`request-configs`、`tokens`、`audits` | 需要任一 `*:read` 权限点才可见 |

`type` 取值 `skill | tool | prompt | resource`。路由守卫按 `meta.perm` 校验，管理后台额外要求 `permCodes` 非空。

## 权限点

`user:read/write`、`role:read/write`、`token:read/write`、`capability:read/write`、`datasource:read/write`、`request-config:read/write`、`community:read/write`、`audit:read`。

按钮级权限用 `userStore.hasPerm('xxx:write')` 控制。`GET /api/permissions` 需要 `role:read`，普通用户拿不到全量权限清单时，角色页会提示无权限。

## 后端契约要点（写代码时别踩）

1. 统一信封 `{code,message,data}`，成功 `code=200`；业务失败也是 HTTP 200，错误码在 body。
2. `Date` 序列化为毫秒时间戳数字；审计查询的 `startTime/endTime` 例外，必须 `yyyy-MM-dd HH:mm:ss`。
3. 分页 `page` 从 1，`size` 上限 100，响应 `{total,list}`。
4. `PUT /api/users/{id}` 必须整包提交 `displayName/isEnabled/roleCodes`，`null` 会被当清空（角色被清空、显示名写空）。
5. Token 能力勾选创建后不可改，只能删了重建；`PUT /api/tokens/{id}/active` 的 `isActive` 是 query 参数（1/0）。
6. 请求配置 `headers` 读出恒为 `******`，原样回传表示沿用。
7. `cursorConfig` 只在创建 Token 的响应里返回一次，旧 Token 无法再生成。
8. 能力 `DELETE` 要求先下线；`BUILTIN` 能力不可改删；已发布能力不可编辑。
9. 审计导出是 CSV blob（带 BOM），不走信封。

## 能力定义结构

- TOOL：`{ inputSchema, dsl? , builtin? }`
- PROMPT：`{ template, argumentsSchema? }`
- RESOURCE：`{ mimeType, contentText? , objectKey? }`
- SKILL：`{ objectKey }`

`dsl` 字段的语法、步骤语义与约束见 [后端 README · DSL 执行引擎](../mcp-server/README.md#dsl-执行引擎)，前端只负责编辑与校验。

## 目录

```
src/
  api/          http 封装与各域接口
  components/   DSL 编辑器、Schema 编辑器、能力表单/详情、选择器、分页等
  layout/       ShellLayout + 三套导航
  router/       路由与守卫
  stores/       用户、健康状态
  types/        全部接口与 DSL 类型
  views/        login / share / studio / admin
```

## 与老产品 `bear-mcp-admin-web` 的取舍

- 保留：三外壳、概览指标、社区点赞榜、详情弹窗、抽屉表单、Token 明文一次性展示。
- 改造：Groovy 工具 → JSON DSL；发布三态 0/1/2 → `lifecycle` + `visibility` 四组合；角色按 code 授权 → 权限数组整体替换。
- 未做：SKILL/Codex/Cursor 安装引导、Token 访问范围、独立「API 能力」实体、能力调试接口（后端没有对应接口）。

## 已知后端缺口（前端已降级处理）

- 无 dashboard 统计接口：概览用 7 个列表的 `total` 拼出来。
- 无 Token 勾选更新、无 cursorConfig 重生成：只能重建 Token。
- 无工具 / Prompt 执行调试接口，只有请求配置的 `/trial`。
- 无公开能力全文检索，社区搜索走后端 `keyword` 模糊匹配。
- 社区 / 创作空间看不到他人工件正文（只有定义与描述）。

更完整的接口清单、页面按钮映射与排期见 [`PLAN.md`](./PLAN.md)。

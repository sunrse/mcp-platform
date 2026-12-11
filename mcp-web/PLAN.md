# mcp-web 前端开发计划 v2（待评审）

> 目标：为 `mcp-server` 后台（`/api/**`，65 个接口）配套 Vue 3 + Element Plus 管理端。
> 本文档是编码前的确认点，确认后按第 11 节分期落代码。目录 `mcp-web/` 已建，当前只有本文档。
>
> **v2 变更**：参考老产品 `bear-mcp-admin-web` 的功能清单，改为「登录 / 社区 / 创作空间 / 管理后台」多外壳结构，补齐概览、社区首页、详情弹窗和信息密度；同时把现有后端不支持的交互（Groovy 调试、SKILL 下载、Token 选择项编辑等）逐条剔除，见第 3 节与第 13 节。

## 1. 范围与边界

**做**：登录、管理后台（概览/用户/角色/能力/数据源/请求配置/Token/审计）、社区（首页/能力广场/我的 MCP/我的 Token）、创作空间（4 类能力创作与发布）。纯前端，直接对接现有接口。

**不做**：MCP 协议层（`/mcp` 不是管理接口）、后端改造、移动端。

## 2. 后端契约：必须先吃透的 11 条

1. 统一信封 `{ code, message, data }`，成功 `code = 200`。
2. **业务失败也是 HTTP 200**，错误码在 body 里（400/401/403/404/500）；只有 `/api/health` 的 DOWN 是 503。拦截器必须判 `code`。
3. 除 `POST /api/auth/login`、`GET /api/health` 外，全部要 `Authorization: Bearer <JWT>`。
4. JWT 默认 24 小时过期，`401` 统一清登录态跳登录页。
5. 所有 `Date` 字段是**毫秒时间戳数字**（没配 Jackson 日期格式），用 `dayjs(ms)` 转。
6. 审计查询的 `startTime/endTime` 例外，必须传 `yyyy-MM-dd HH:mm:ss`。
7. 分页返回 `{ total, list }`，入参 `page`（从 1 开始）/`size`（后端上限 100）。
8. 默认拒绝跨域（`cors.allowed-origins` 为空不放行）；开发用 Vite proxy。
9. 审计导出是二进制 CSV，`responseType: 'blob'`，不走信封。
10. **改用户必须整包提交**：`PUT /api/users/{id}` 里 `displayName`、`isEnabled`、`roleCodes` 三个字段必须都带上。后端对 `roleCodes = null` 的处理是「清空全部角色」，`displayName = null` 会把显示名写空。不能做「只提交角色」的局部更新。
11. **Token 的能力勾选创建后不可修改**：没有 `PUT selections` 类接口，`PUT /api/tokens/{id}/active` 只能改启停。要换能力只能删了重建。

另外两个字段坑：`isActive` 是 query 参数不是 body；请求配置的 `headers` 读出来是掩码 `******`。

## 3. 与老产品的对照取舍

| 老产品能力 | 本项目的处理 | 原因 |
|---|---|---|
| 三套外壳（登录/后台/社区+创作） | **借鉴**，拆成登录 / 社区 / 创作空间 / 管理后台 | 后端本身就是「后台面 `/api` + 用户自助 `/api/me`」两套权限模型，拆壳更贴合 |
| 概览 6 张指标卡 + 最近调用 | **借鉴**，卡片用列表 `total` 拼，最近调用取审计 | 无统计接口，但数据能凑出来 |
| 社区首页 + 4 个点赞榜 | **借鉴** | 社区列表支持按点赞倒序，可做榜单 |
| 能力详情弹窗、调用详情弹窗 | **借鉴** | 能力定义、审计字段都在返回里 |
| 创作编辑器（Skill/Tool/Prompt/Resource/API） | **借鉴形态，重做字段** | 老版是 Groovy 脚本 + API/数据源白名单；本项目是 JSON DSL + 引用已发布数据源/请求配置 |
| 发布三态 0/1/2 | **改造** | 本项目是 `lifecycle` 三态 + `visibility` 两态，4 种组合，见第 9 节 |
| 工具/Prompt/API 调试 | **部分保留** | 只有请求配置有 `/trial` 试调；工具与 Prompt 没有调试接口 |
| Cursor 安装 / Codex 安装 / ZIP 下载 | **不做** | 无下载接口；`cursorConfig` 只在创建 Token 时返回一次 |
| Token 访问范围（列表/调用） | **不做** | 后端无此字段 |
| 角色按 code 授权（`PUT /roles/{code}/tools` 等） | **改造** | 本项目按能力数组整体替换 `PUT /api/roles/{id}/capabilities` |
| 用户「分配角色」独立弹窗 | **改造进编辑抽屉** | 见第 2 节第 10 条，局部提交会清空角色 |
| 单独「API 能力」实体 | **不做** | HTTP 能力就是 TOOL + `dsl.http` 步骤，引用已发布的请求配置 |
| 未知页面兜底动态表单 | **不做** | 路由是静态规划的，不需要兜底渲染 |

## 4. 三套外壳与路由

```
未登录 → /login

社区壳（登录即可，主导航）
/                      社区首页（统计卡 + 点赞榜 + 搜索）
/community/:type       能力广场列表（type = skill | tool | prompt | resource）
/me/mcp                我的 MCP 配置
/me/tokens             我的 Token 管理

创作空间壳（登录即可）
/studio                创作首页（4 个入口 + 我的能力统计）
/studio/:type          我的能力列表（type = skill | tool | prompt | resource）
/studio/:type/new      新建编辑器
/studio/:type/:id      编辑编辑器

管理后台壳（按权限点进）
/admin/dashboard       概览
/admin/users           用户管理        user:read
/admin/roles           角色管理        role:read
/admin/capabilities    能力管理        capability:read
/admin/datasources     数据源管理      datasource:read
/admin/request-configs 请求配置        request-config:read
/admin/tokens           Token 管理      token:read
/admin/audits          审计日志        audit:read
```

顶栏统一放：当前用户、切换入口（社区 / 创作空间 / 管理后台，按权限显隐）、健康状态点、退出。「管理后台」入口仅当用户至少有一个后台权限点时出现；否则不显示，也不能直达（守卫提示「当前账号没有该页面权限」并回社区首页）。

## 5. 接口全量清单

65 个，全部 `/api` 下。

### 5.1 认证（2）

| 方法 | 路径 | 权限 | 入参 | 返回 |
|---|---|---|---|---|
| POST | `/api/auth/login` | 免登录 | `{username, password}` | `{token, userId, username, displayName}` |
| GET | `/api/auth/me` | 登录 | — | `{userId, username, displayName, permCodes[]}` |

### 5.2 用户（6，`user:read` / `user:write`）

| 方法 | 路径 | 入参 | 返回 |
|---|---|---|---|
| GET | `/api/users` | `keyword,page,size` | `PageResult<UserRes>` |
| GET | `/api/users/{id}` | — | `UserRes` |
| POST | `/api/users` | `{username,password,displayName,isEnabled,roleCodes[]}` | `UserRes` |
| PUT | `/api/users/{id}` | `{displayName,isEnabled,roleCodes[]}`（整包） | `UserRes` |
| PUT | `/api/users/{id}/password` | `{newPassword}` | 空 |
| DELETE | `/api/users/{id}` | — | 空 |

`UserRes`：`id, username, displayName, isEnabled, roleCodes[], createTime`。用户名与密码创建后不可改。

### 5.3 角色（7，`role:read` / `role:write`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/roles` | 全量列表，不分页 |
| GET | `/api/roles/{id}` | 详情 |
| POST | `/api/roles` | `{roleCode, roleName, description, isEnabled, permCodes[]}` |
| PUT | `/api/roles/{id}` | 同上，`roleCode` 忽略 |
| DELETE | `/api/roles/{id}` | ADMIN 不可删 |
| GET | `/api/roles/{id}/capabilities` | `List<{capabilityType, capabilityCode}>` |
| PUT | `/api/roles/{id}/capabilities` | body 即能力引用数组，整体替换 |
| GET | `/api/roles/capabilities/options` | 可授权能力 `List<CapabilityRes>` |

`RoleRes`：`id, roleCode, roleName, description, isBuiltin, isEnabled, permCodes[], createTime`。

### 5.4 权限点（1）

`GET /api/permissions`（`role:read`）→ `List<{permCode, module, description}>`，共 15 个，只读。

### 5.5 能力（7，`capability:read` / `capability:write`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/capabilities` | `capabilityType, keyword, lifecycle, page, size` |
| GET | `/api/capabilities/{id}` | 含 `definition` 原文 |
| POST | `/api/capabilities` | `CapabilitySaveReq` |
| PUT | `/api/capabilities/{id}` | 仅 DRAFT/OFFLINE 可改，编码不可改 |
| POST | `/api/capabilities/{id}/publish` | 发布前服务端再校验 |
| POST | `/api/capabilities/{id}/offline` | 仅 PUBLISHED 可下线 |
| DELETE | `/api/capabilities/{id}` | 已发布须先下线；BUILTIN 不可删改 |

`CapabilityRes`：`id, capabilityType, capabilityCode, name, description, category, source, definition, lifecycle, visibility, ownerId, rateLimitPerMinute, createTime, updateTime`。

`definition` 按类型：

- `TOOL`：`{ inputSchema: JSONSchema, dsl?: {...} | builtin?: "工具编码" }`
- `PROMPT`：`{ template, argumentsSchema?: { properties, required } }`
- `RESOURCE`：`{ mimeType, contentText? | objectKey? }`
- `SKILL`：`{ objectKey }`

### 5.6 数据源（9，`datasource:read` / `datasource:write`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/datasources` | `keyword, lifecycle, page, size` |
| GET | `/api/datasources/{id}` | 不含密码 |
| POST | `/api/datasources` | `DataSourceSaveReq` |
| PUT | `/api/datasources/{id}` | 密码留空 = 沿用原值 |
| POST | `/api/datasources/{id}/publish` | 发布前验证连通性 + 只读 |
| POST | `/api/datasources/{id}/offline` | — |
| DELETE | `/api/datasources/{id}` | — |
| POST | `/api/datasources/test` | 用表单信息测试，未保存也能测 |
| POST | `/api/datasources/{id}/test` | 用已保存信息测试 |

`DataSourceSaveReq`：`datasourceKey, name, dbType(默认 MYSQL), jdbcUrl, username, password, extraJdbcProps, description`。

### 5.7 请求配置（8，`request-config:read` / `request-config:write`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/request-configs` | `keyword, lifecycle, page, size` |
| GET | `/api/request-configs/{id}` | `headers` 恒为 `******` |
| POST | `/api/request-configs` | `RequestConfigSaveReq` |
| PUT | `/api/request-configs/{id}` | 同上 |
| POST | `/api/request-configs/{id}/publish` | — |
| POST | `/api/request-configs/{id}/offline` | — |
| DELETE | `/api/request-configs/{id}` | — |
| POST | `/api/request-configs/{id}/trial` | body 任意参数 Map → `{status, durationMs, body}` |

`RequestConfigSaveReq`：`requestId, name, method, url, headers, bodyTemplate, paramsDefault, connectTimeoutMs, readTimeoutMs, description, category`。

### 5.8 Token（5，`token:read` / `token:write`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/tokens` | `userId` 可选 |
| GET | `/api/tokens/candidates` | 必传 `userId` |
| POST | `/api/tokens` | `{userId, tokenName, expireTime, capabilities[]}` → `{tokenPlainText, token}` |
| PUT | `/api/tokens/{id}/active` | query `isActive` = 1/0 |
| DELETE | `/api/tokens/{id}` | — |

### 5.9 我的 MCP / 创作空间 / 文件（14，仅登录）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/me/capabilities` | 我的候选能力（角色上限） |
| GET | `/api/me/tokens` | 我的 Token 列表 |
| POST | `/api/me/tokens` | 返回明文 + `cursorConfig` |
| PUT | `/api/me/tokens/{id}/active` | query `isActive` |
| DELETE | `/api/me/tokens/{id}` | — |
| GET | `/api/me/studio/capabilities` | 我创建的能力，分页 |
| GET | `/api/me/studio/capabilities/{id}` | 仅本人 |
| POST | `/api/me/studio/capabilities` | `CapabilitySaveReq` |
| PUT | `/api/me/studio/capabilities/{id}` | 仅本人 |
| POST | `/api/me/studio/capabilities/{id}/publish` | 仅本人 |
| POST | `/api/me/studio/capabilities/{id}/offline` | 仅本人 |
| DELETE | `/api/me/studio/capabilities/{id}` | 仅本人 |
| POST | `/api/me/studio/files` | multipart `file`，≤5MB → `{objectKey, fileName, size}` |
| GET | `/api/me/studio/files/text` | `objectKey`，仅本人文件，≤256KB |

### 5.10 审计（2，`audit:read`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/audits` | `phase, userId, capabilityType, capabilityCode, status, startTime, endTime, page, size` |
| GET | `/api/audits/export` | 同条件，CSV（上限 1 万条） |

`phase`：`ADMIN`/`MCP`；`status`：`SUCCESS`/`FAILED`/`DENIED`。

### 5.11 能力广场（3，`community:read` / `community:write`）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/community/capabilities` | `capabilityType, keyword, page, size`，按点赞数倒序 |
| POST | `/api/community/capabilities/{type}/{code}/like` | 点赞 |
| DELETE | `/api/community/capabilities/{type}/{code}/like` | 取消 |

### 5.12 健康检查（1，免登录）

`GET /api/health` → `{application, mysql, redis, s3, status}`，UP 200 / DOWN 503，body 仍是信封。

## 6. 页面清单（含按钮与交互）

### 6.1 登录 `/login`

- 左侧品牌区：`MCP 能力平台`、标语「让企业 AI 能力可管理、可授权、可审计」、三条能力标签（统一能力目录 / 精细权限控制 / 全链路调用审计）。
- 右侧表单：用户名、密码、登录按钮、失败 Alert。
- 成功后写 `localStorage`（token + 用户快照），再拉 `/api/auth/me` 拿 `permCodes`，按权限落到 `/admin/dashboard` 或 `/`。

### 6.2 社区壳

**首页 `/`**

- 搜索框（回车跳 `/community/tool` 并带 keyword）。
- 4 张统计卡：公开 Skills / MCP Tools / MCP Prompts / MCP Resources，点击跳对应列表；数值用各类型 `community/capabilities?size=1` 的 `total`。
- 4 个点赞榜（Skill / Tool / Prompt / Resource 各取 `size=5`），榜单项点击开详情弹窗。
- 规则说明卡：「公开负责发现，调用仍走权限」。

**列表 `/community/:type`**

- 顶部：类型页签（Skills / Tools / Prompts / Resources）、搜索框、计数。
- 卡片：名称、编码、描述、分类、点赞数、是否已赞；按钮「查看」「点赞 / 取消」。
- Tools 页签内再分「全部 / 内置工具 / 用户创建」（用 `source` 过滤，前端本地筛）。
- 详情弹窗：基础信息 + 按类型渲染定义（Tool 的 inputSchema、Prompt 模板、Resource 的 MIME/文本、Skill 的 objectKey），底部点赞（API 类不适用，无 API 页签）。

**我的 MCP `/me/mcp`**

- 左侧 Token 列表（单选），按钮「新建 Token」「管理」。
- 右侧三块：MCP Tools / Prompts / Resources，显示该 Token 已勾选的能力（**只读**），顶部「全选 / 清空」仅对新建态生效。
- 底部：「以此配置新建 Token」（创建成功后弹明文 + `cursorConfig`）、「复制 Cursor 配置」（仅创建响应里有，旧 Token 不可再生成）。
- 顶部说明条：现有 Token 的勾选不可修改，改配置需新建 Token 并替换。

**我的 Token `/me/tokens`**

- 卡片列表：名称、前缀、状态、过期时间、勾选能力摘要；按钮「新建」「启停」「删除」。
- 新建弹窗：名称、过期时间（可空）、能力勾选（来自 `/api/me/capabilities`）→ 成功后一次性明文弹窗。

### 6.3 创作空间壳

**首页 `/studio`**

- 4 个入口卡：Skills 创作 / Tools 创作 / Prompts 创作 / Resources 创作，各带「我创建的 N 个 / 已发布 N 个」。
- 流程条：选择类型 → 完善内容 → 发布 → 设为公开。

**列表 `/studio/:type`**

- 搜索 + 状态筛选（全部 / 草稿 / 已发布 / 已下线）+ 可见性筛选（私有 / 公开）。
- 卡片操作：编辑、发布/下线、设为公开/私有（草稿时禁用）、删除；空态给「新建」引导。

**编辑器（4 类共用一套壳，字段不同）**

通用：返回、保存、发布/下线、公开/私有；右侧或底部「定义预览」原始 JSON。

- **TOOL**：工具编码、名称、描述、分类、限流；`inputSchema` 结构化编辑器（字段名/类型/必填/描述 → 生成 JSON Schema）；执行体二选一：
  - DSL：步骤编辑器，支持 `http / sql / template / pick` 四类，步骤有 id、超时、`${}` 引用校验；http 步选请求配置、sql 步选数据源并写 SQL 模板（`#{}` 参数）；pick 选 from + path；
  - 内置工具：只读展示（BUILTIN 工具不允许用户改）。
  - 步骤选择器的下拉依赖已发布数据源/请求配置；没有对应权限时降级为手填 key + 提示。
- **PROMPT**：名称/编码/描述/分类；参数表（参数名、描述、是否必填 → `argumentsSchema`）；模板文本域（`${参数名}`）；本地「预览渲染」用当前参数值替换。
- **RESOURCE**：MIME 类型（下拉常用值 + 手填）、内联文本或上传文件二选一；上传后用 `/api/me/studio/files/text` 读回预览。
- **SKILL**：上传 SKILL.md（后端不限类型，前端建议 `.md`），回填 `objectKey`；预览 markdown；显示文件名/大小。

> 后端没有工具、Prompt 的执行调试接口，编辑器只做「定义校验 + 保存」，不承诺「能跑通」。真正验证要发布后用 MCP 客户端调用，这一点在页面上写清楚，避免用户误以为保存即生效。

### 6.4 管理后台壳

**概览 `/admin/dashboard`**

- 指标卡（按权限显隐）：用户总数、角色数、Token 总数、已发布能力、请求配置数、今日调用数；可选数据源数。
- 「今日调用」用审计接口 `startTime=今天 00:00:00&endTime=今天 23:59:59&size=1` 取 `total`。
- 最近调用表（`size=10`）：时间 / 来源 / 能力 / 动作 / 用户 / 状态 / 耗时。
- 刷新按钮；数据加载失败单卡降级，不整页报错。

**用户 `/admin/users`**

- 表格：用户名、显示名、角色、状态、创建时间。
- 操作：编辑、重置密码、删除（禁止删自己、禁止删最后一个管理员）。
- 编辑抽屉：显示名、启用状态、角色多选（整包提交，见第 2 节第 10 条）。**不做独立的「分配角色」弹窗**。
- 新建抽屉：用户名、初始密码、显示名、状态、角色。

**角色 `/admin/roles`**

- 表格：编码、名称、说明、内置标记、状态、权限点数。
- 新建/编辑抽屉：编码（编辑禁用）、名称、说明、状态、**权限点勾选**（按 8 个模块分组）。
- 「能力授权」抽屉：按类型分组的全选/清空 + 复选框（4 类能力一起提交 `PUT /capabilities`）。
- 内置 ADMIN：编码/删除禁用，权限点编辑提示「由代码常量维护，启动时自动补齐」。

**能力管理 `/admin/capabilities`**

- 顶部分类页签（全部 / Tool / Prompt / Resource / Skill）+ 关键字 + 生命周期筛选。
- 表格：编码、名称、类型、来源、可见性、生命周期、创建人、更新时间。
- 操作：编辑（仅 DRAFT/OFFLINE、非 BUILTIN）、发布、下线、删除、查看详情（BUILTIN 只读）。
- 编辑器复用创作空间组件（管理端多一个「创建人」展示）。

**数据源 `/admin/datasources`**

- 表格：编码、名称、类型、JDBC URL、账号、生命周期。
- 抽屉：编码（编辑禁用）、名称、类型、JDBC URL、账号、密码、附加参数、说明；底部「测试连接」（新建时用表单值，编辑时先用已保存值）。
- 操作：发布（失败会返回连通性原因）、下线、删除。

**请求配置 `/admin/request-configs`**

- 表格：请求 ID、名称、方法、URL、分类、生命周期。
- 抽屉：请求 ID、名称、方法、URL、请求头 JSON、Body 模板、默认参数 JSON、超时、说明、分类。
- 试调抽屉：参数键值编辑器 → 结果区（状态码/耗时/响应体美化）。
- `headers` 处理：读取是 `******`，用户不改就原样回传。

**Token `/admin/tokens`**

- 表格：名称、所属用户、前缀、状态、过期时间、勾选能力数。
- 新建抽屉：选用户 → 拉 `/api/tokens/candidates?userId=` → 能力勾选 → 创建成功弹一次性明文。
- 操作：启停（query `isActive`）、删除。无「编辑能力」入口，界面上说明需重建。

**审计 `/admin/audits`**

- 筛选：来源（ADMIN/MCP）、用户 ID、能力类型、能力编码、结果、时间范围（`yyyy-MM-dd HH:mm:ss`）。
- 表格：时间、来源、用户、能力、动作、结果、耗时、traceId（截断展示）。
- 详情弹窗：完整字段 + 请求参数 + 错误信息。
- 导出 CSV（blob，带 BOM）。

### 6.5 公共弹窗

| 弹窗 | 触发 | 内容 |
|---|---|---|
| Token 明文 | 创建 Token 成功 | 明文 + `cursorConfig`，只显示一次，一键复制 |
| 能力详情 | 社区卡片 / 能力管理查看 | 基础信息 + 定义按类型渲染 |
| 审计详情 | 审计列表 | 完整记录 |
| 能力授权 | 角色页 | 四类能力分组勾选 |
| 重置密码 | 用户页 | 新密码输入 |
| 删除确认 | 所有删除 | 文案说明连带影响（能力会清角色授权与 Token 勾选、删用户会清其 Token） |

## 7. 权限落地

- 菜单与路由由 `meta.perm` 决定：没有权限点不显示、也进不去。
- 按钮按 `xxx:write` 控制；后端仍会校验。
- 社区与创作空间只要求登录，不要求权限点；所以普通用户（无任何 `*:read`）也有可用界面。
- 内置 ADMIN 每次启动由后端补齐全部权限点，界面不提供「给 ADMIN 减权限」。
- 用户编辑必须整包提交角色，避免第 2 节第 10 条的角色被清空。

## 8. 技术选型与工程结构

**栈**：Vue 3 + TypeScript + Vite + Vue Router 4 + Pinia + Element Plus + `@element-plus/icons-vue` + Axios + dayjs。

**不做**：国际化、暗色主题、移动端适配（先按 1280px+ 桌面端）。

**联调**：Vite `server.proxy['/api'] → http://localhost:8080`，规避默认拒绝跨域。

```
mcp-web/
├── PLAN.md
├── package.json / vite.config.ts / tsconfig.json / index.html
└── src/
    ├── main.ts / App.vue
    ├── api/          # http.ts + 按模块拆分
    ├── types/        # 与后端 DTO/VO 对应
    ├── stores/       # user（token/profile/permCodes）、app（健康状态）
    ├── router/       # routes.ts + guard.ts
    ├── layout/       # AdminLayout / ShareLayout / StudioLayout / HeaderBar
    ├── views/
    │   ├── login/
    │   ├── admin/    # dashboard/users/roles/capabilities/
    │   │             # datasources/request-configs/tokens/audits
    │   ├── share/    # home/community/me-mcp/me-tokens
    │   └── studio/   # home/list/editors
    ├── components/   # AppTable、StatusTag、JsonEditor、CapabilityPicker、
    │                 # PermissionPicker、FileUploader、DefinitionViewer
    ├── utils/        # 权限、日期、下载、JSON 校验
    └── styles/
```

关键公共件：

- `http.ts`：注入 Bearer、`code !== 200` 抛错并提示、401 清态跳登录、blob 独立出口。
- `AppTable`：toolbar + 表格 + 分页统一封装。
- `CapabilityPicker`：按类型分组，角色授权、Token 勾选、我的 MCP 复用。
- `JsonEditor`：`el-input textarea` + 格式化/校验；先不引 Monaco。
- `DefinitionViewer`：按类型把 `definition` 渲染成人能看的摘要，替代一坨 JSON。

## 9. 状态与文案映射

| lifecycle | visibility | 列表标签 | 是否对外可见 | 可编辑 | 主按钮 |
|---|---|---|---|---|---|
| DRAFT | 任意 | 草稿（灰） | 否 | 是 | 发布 |
| PUBLISHED | PRIVATE | 已发布·私有（蓝） | 仅授权 Token | 否 | 下线 |
| PUBLISHED | PUBLIC | 已发布·公开（绿） | 社区可见 | 否 | 下线 |
| OFFLINE | 任意 | 已下线（橙） | 否 | 是 | 发布 |

老产品用 `0/1/2` 把发布与可见性合并，本项目拆成两个维度，界面上必须分开展示，不能混成一个「上架/公开」按钮。

审计状态：`SUCCESS` 绿 / `FAILED` 红 / `DENIED` 橙。来源：`ADMIN` 蓝 / `MCP` 紫。

## 10. 需要专门设计的交互

**① 能力定义编辑器**：按类型给结构化表单 + 原始 JSON 兜底；类型创建后不可改；保存前前端先校验必填与 JSON 合法性，减少 400 往返。

**② DSL 步骤编辑器**：步骤可增删、上下移；每个步骤的引用只能指向 `input` 或前序步骤（前端做一遍同名校验）；`sql` 步骤必须选数据源，`http` 步骤必须选已发布请求配置；没有对应权限时降级手填并提示。

**③ 发布/下线状态机**：按钮随状态变化；BUILTIN 全禁用并注明「代码维护」；删除前说清连带影响。

**④ Token 一次性明文**：创建后强弹窗、复制按钮、明确「关闭后无法再次查看」；旧 Token 无重新生成入口。

**⑤ 审计导出**：blob 下载 + 时间格式严格；查询条件与列表共用状态。

**⑥ 请求配置试调**：参数键值编辑器，结果面板做 JSON 美化，非 JSON 原样展示；`******` 掩码语义在表单旁注明。

## 11. 分期实施计划

| 阶段 | 内容 | 产出 | 预估 |
|---|---|---|---|
| P0 | 工程初始化、三套 Layout、登录、http 封装、路由守卫 | 能登录并切换外壳 | 0.5d |
| P1 | 管理后台基础：用户、角色（权限点 + 能力授权） | 权限模型完整可用 | 1d |
| P2 | 能力管理 + 能力定义编辑器（含 DSL 步骤编辑器） | 核心能力 CRUD + 复用组件 | 1.5d |
| P3 | 数据源、请求配置、试调 | 配置类资产闭环 | 1d |
| P4 | 社区：首页、列表、详情、点赞、我的 MCP、我的 Token | 前台消费闭环 | 1d |
| P5 | 创作空间：首页、列表、4 类编辑器、文件上传 | 用户自建闭环 | 1.5d |
| P6 | 概览、审计、空态/loading/错误态、构建校验、README | 可交付 | 1d |

每阶段结束跑 `vue-tsc` + `vite build`，给出该阶段页面清单。

## 12. 验收标准

1. `npm run build` 零 TS 报错，`npm run dev` 可启动。
2. 登录后菜单按 `permCodes` 正确显隐；无后台权限的账号只能看到社区与创作空间。
3. 8 个后台页面 + 4 个社区页面 + 5 个创作页面全部完成「列表/筛选/新增/编辑/删除/状态流转」中的适用操作。
4. 四类能力都能结构化编辑、保存、发布、设为公开。
5. Token 明文只出现一次；启停走 query 参数；旧 Token 变更能力时引导重建。
6. 审计 7 个条件筛选正常，CSV 导出正常，时间格式正确。
7. 401 自动跳登录；业务错误统一提示，不出现「HTTP 200 却静默成功」。
8. 用户编辑始终整包提交，编辑后角色与显示名不丢。

## 13. 后端缺口（本次不补，界面需绕开或提示）

1. **用户局部更新会清数据**：`PUT /api/users/{id}` 对 `roleCodes/displayName` 为 null 时按清空处理 → 前端强制整包提交；建议后端改成「null 表示不修改」。
2. **Token 能力勾选不可改**：没有更新选择项的接口，改配置只能删了重建；「我的 MCP」不能真正「保存配置」。
3. **`cursorConfig` 只在创建时生成**：已有 Token 无法再次一键配置 Cursor / 生成 mcp.json。
4. **看不到他人工件正文**：`/api/me/studio/files/text` 只允许读自己前缀的 objectKey，社区里 SKILL/RESOURCE 详情只能看元数据，不能预览内容。
5. **普通用户可能选不到 DSL 依赖**：`datasources` 与 `request-configs` 需要读写权限点，没有权限的用户在步骤里只能手填 key。
6. **工具/Prompt 无调试接口**：创作编辑器只能校验定义，不能执行验证（请求配置有 trial，能力没有）。
7. **没有独立「API 能力」实体**：HTTP 能力 = TOOL + `dsl.http` 步骤，且普通用户无法自建请求配置，只能引用管理员的。
8. **无下载/安装能力**：没有 SKILL ZIP、Codex/Cursor 安装包、deeplink 接口。
9. **无统计接口**：概览是 7~9 个列表请求拼出来的，建议前端做 30s 缓存；后续后端补 `/api/dashboard` 更好。
10. **审计未真正脱敏**：`request_params` 只截断不掩码，展示时按原文。

## 14. 需要你确认的 5 件事

1. **外壳结构**：按「社区 / 创作空间 / 管理后台」三套壳拆（推荐，贴近老产品与后端权限模型），还是只做一个后台菜单？
2. **技术栈**：Vue 3 + TypeScript + Vite + Pinia + Element Plus，可以吗？（不用 TS 现在说，改造成本最低）
3. **能力编辑器深度**：MVP 先做「JSON 文本域 + 校验/格式化」，还是一步到位做 DSL 步骤编辑器？（后者多约 1 天）
4. **概览页**：接受用列表 `total` 拼指标卡，还是砍掉概览、登录后直接进业务页？
5. 要不要我把第 13 节的缺口整理成一份给后端的补充需求（用户局部更新、Token 选择项更新、dashboard 统计、文件预览）？

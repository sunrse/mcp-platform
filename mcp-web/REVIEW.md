# MCP Web 前端代码审查报告

审查对象：`mcp-web`（Vue 3 + TypeScript + Element Plus + Pinia + Vue Router）
审查范围：`src` 下全部页面、组件、API、Store、路由、工具函数，并对照 `mcp-server` 的权限映射、状态机与返回结构逐项核验。
审查结论：整体分层清晰，接口路径、分页信封、时间戳、主要 VO/DTO 与后端一致；没有发现 P0 级阻断问题。本轮已直接修复 1 个数据风险、1 个功能不可用问题及一批状态机 / 数据丢失 / 权限陈旧问题。社区外壳与 `community:read` 的权限模型冲突仍需产品拍板。

## 一、已直接修复

### P1：角色能力授权可能被整体清空

`Roles.vue` 原逻辑在打开授权抽屉时先清空 `grantRefs`，再用 `Promise.all` 拉取「当前授权 + 可授权能力」。任一请求失败（例如缺少 `capability:read` 或网络异常）后 `options` 为空，但「保存授权」仍可点击，保存即把该角色能力上限整体替换为空。

处理：

- 增加 `grantLoaded` 状态，只有两项数据都拉取成功才允许保存；失败时展示错误并禁用按钮。
- 内置角色不再显示「编辑 / 能力授权 / 删除」，后端明确拒绝修改内置角色，避免点击必报错。
- 位置：`src/views/admin/Roles.vue:37-42`、`:79-89`、`:193-217`。

### P1：数据源编辑态「测试连接」必定失败

编辑已有数据源时密码留空是正常操作（后端 `update` 会沿用旧密码），但原 `testForm` 把空密码放进请求体调用 `testConnection`，后端必然认证失败。

处理：

- 编辑态且密码为空时改调 `testSaved(id)`，使用后端已保存的密码测试；创建态或填写了新密码时仍走表单测试。
- 同时补上 `extraJdbcProps` 的 JSON 合法性校验，避免把非法 JSON 提交给后端。
- 位置：`src/views/admin/DataSources.vue:221-238`。

### P2：已发布的数据源 / 请求配置仍显示「编辑」「删除」

后端 `update/delete` 只允许 `DRAFT` / `OFFLINE`，原页面却对 `PUBLISHED` 也展示这两个按钮，点击必然报「只有草稿或已下线状态可以编辑 / 请先下线再删除」。

处理：

- 数据源、请求配置的操作列按 `row.lifecycle !== 'PUBLISHED'` 控制编辑 / 删除的显示；发布中的记录只保留「测试 / 试调 / 下线」。
- 位置：`src/views/admin/DataSources.vue:40-44`、`src/views/admin/RequestConfigs.vue:39-43`。

### P2：创作空间把用户自建能力当成内置工具

`studio/Editor.vue` 原来把 `meApi.capabilities()` 全量结果传给 `builtinTools`，用户可以把他人或自己的普通 Tool 当作 `builtin` 引用，但运行期没有对应内置实现。

处理：

- 只保留 `source === 'BUILTIN'` 的项。
- 位置：`src/views/studio/Editor.vue:144`。

### P2：DSL 依赖可选到已下线配置

创作空间加载数据源 / 请求配置时未限制生命周期，DSL 可以选到已下线项；静态校验能过，运行期 `CapabilityDslEngine` 会因「配置未发布」失败。

处理：

- 两处列表都增加 `lifecycle: 'PUBLISHED'`。
- 位置：`src/views/studio/Editor.vue:151`、`:158`。

### P2：Schema / Prompt 参数编辑丢字段

`SchemaEditor` 每次重建只返回 `{ type, properties, required }`，会丢掉 `$schema`、`additionalProperties`、`title` 以及属性的 `enum`、`format`、`items`、`default`；`CapabilityForm` 的 Prompt 参数表固定 `type: 'string'` 并整体覆盖 `argumentsSchema`。

处理：

- `SchemaEditor.build()` 展开原 schema，属性行保留原始片段，只覆盖用户实际编辑的 `type/description/required`。
- Prompt 参数行新增类型选择（string / number / integer / boolean），保留原始属性片段；并加 `props.type === 'PROMPT'` 守卫，避免加载非 Prompt 能力时把空 `argumentsSchema` 注入 Tool/Skill/Resource 定义。
- 位置：`src/components/dsl/SchemaEditor.vue:73-89`、`src/components/capability/CapabilityForm.vue:277-304`。

### P2：前端权限 / 资料陈旧

`stores/user.ts` 启动时从 localStorage 恢复 profile，路由守卫只在 `!profile` 时调用 `fetchMe()`；管理员改角色或权限后，前端会一直使用旧权限。且 `hasAdminAccess` 只看「有没有任意权限点」，仅有 `community:*` 的账号也会进入管理壳。

处理：

- 路由守卫每次应用启动至少刷新一次 profile；登录态失效时正常回登录页。
- `hasAdminAccess` 改为必须命中后台治理权限（`user:read` / `role:read` / `token:read` / `capability:read` / `request-config:read` / `datasource:read` / `audit:read` 之一）。
- 位置：`src/router/index.ts:139-155`、`src/stores/user.ts:20-32`。

### P2：管理 Token 页强依赖 `user:read`，且用户列表固定 100 条

只有 `token:read/write` 的账号打开页面会因 `userApi.page()` 403 拿到空用户列表，无法选用户；固定 100 条也无法覆盖大租户。

处理：

- 有 `user:read` 时用远程搜索（每次 50 条，按关键字查询并合并结果）；无该权限时隐藏用户下拉，改为直接输入用户 ID。
- 位置：`src/views/admin/Tokens.vue:11-19`、`:62-79`、`:138-190`。

### P2：导出与上传的健壮性

- `downloadBlob` 固定 30s 超时；后端业务失败仍返回 HTTP 200 + JSON，`responseType=blob` 时会把错误 JSON 当 CSV 下载，且页面会重复弹「导出失败」。
- `upload()` 手动设置 `Content-Type: multipart/form-data`，会覆盖浏览器自动生成的 boundary。

处理：

- 导出超时改为 120s；检测 `content-type: application/json` 后解析错误消息、弹出并抛错；审计页不再重复提示。
- 上传移除手动 Content-Type，并单独放宽到 60s。
- 位置：`src/api/http.ts:79-100`、`src/views/admin/Audits.vue:216-227`。

### P3：登录与社区体验

- 登录页把 `?redirect=` 直接交给 `router.replace`，存在 `//evil.com` 开放重定向风险；按钮文案「登录管理控制台」对社区用户不准确。
- 社区列表 / 首页并发请求在无 `community:read` 时会产生 8 条错误 toast。
- 社区点赞回写详情时只比较 `capabilityCode`，未比较 `capabilityType`。

处理：

- 只接受站内绝对路径（以 `/` 开头且不以 `//` 开头）；按钮改为「登录」。
- 社区请求改为静默失败，列表页 / 首页各自最多展示一条权限或服务提示，不再刷屏。
- 点赞回写同时比较类型；修正「我的 MCP」文案错字；删除 `Users.vue` 死代码。
- 位置：`src/views/login/index.vue:42`、`:77-80`、`src/views/share/Community.vue:85-110`、`src/views/share/Home.vue:94-118`、`src/views/share/MeMcp.vue:5`。

## 二、仍需决策或后续处理

### 1. 社区外壳与 `community:read` 的权限模型冲突（最高优先）

后端 `PermissionPathMapping` 规定 `GET/POST /api/community/**` 需要 `community:read` / `community:write`，但前端社区路由没有 `meta.perm`，默认无角色的普通用户进入社区首页会并发 8 个接口全部 403。当前已把错误提示收敛为一条，但「普通用户能否看社区」仍是产品问题，不是前端能单独解决的。

可选方向，二选一：

1. 后端把 `GET /api/community/**` 放开为「登录即可」，写操作仍要求 `community:write`。这样社区真正成为公开能力广场。
2. 保留后端限制，前端给社区路由加 `community:read`，并在导航 / 首页对无权限用户隐藏入口或展示申请权限的说明；同时给默认普通用户角色补上 `community:read`。

建议优先选 1：社区定位是「公开负责发现」，只读接口强绑权限与产品定位相矛盾。

### 2. 其他建议（未在本轮改动）

- **创作空间新建后的发布流程**：当前新建保存后只提示「再次点击发布」，靠路由切换避免竞态，交互上多一步。可改为 `create` 返回 id 后直接 `publish(id)`，或保存成功后自动进入编辑态并聚焦发布按钮。
- **`CapabilityForm` 的执行体切换是破坏性的**：从 DSL 切到 builtin 会 `delete def.dsl`，切回来只得到空 DSL；建议切换前确认或保留两份草稿。
- **`SchemaEditor` 只覆盖扁平对象**：嵌套 `object/array` 仍要编辑原始 JSON；目前已保留原始字段，但表格无法展开子字段。
- **`PermissionPicker` 多组共享同一个 `modelValue`**：已按 Element Plus 当前行为验证可用，但建议后续升级 Element Plus 时回归一次跨组勾选。
- **`CapabilityForm` 的 Prompt 预览**只做字符串替换，不校验参数类型 / 必填，和后端渲染可能有差异。
- **工程化**：无 ESLint / Prettier / 单测；`TYPE_TAG as any` 等模板断言仍在；Element Plus 全量引入导致主包约 1.29 MB（gzip 419 KB），后续可按需引入或 `manualChunks`。
- **`DataSources` 编辑态测试的语义**：密码留空时测试的是「已保存配置」，不是当前表单里未保存的 URL / 账号；页面已用文案说明。若要验证未保存的修改，需要让用户填写密码，或后端提供「用旧密码 + 新参数」的测试接口。

## 三、验证

- `npx vue-tsc --noEmit`：通过。
- `npm run build`（含 `vue-tsc`）：通过，产物生成正常。
- 未启动后端做端到端联调；本轮改动均为前端行为与校验层，后端契约未变。

## 四、本轮改动文件

`src/utils/index.ts`、`src/api/http.ts`、`src/api/community.ts`、`src/stores/user.ts`、`src/router/index.ts`、`src/components/dsl/SchemaEditor.vue`、`src/components/capability/CapabilityForm.vue`、`src/views/login/index.vue`、`src/views/admin/Roles.vue`、`src/views/admin/DataSources.vue`、`src/views/admin/RequestConfigs.vue`、`src/views/admin/Capabilities.vue`、`src/views/admin/Tokens.vue`、`src/views/admin/Audits.vue`、`src/views/admin/Users.vue`、`src/views/studio/Editor.vue`、`src/views/share/Home.vue`、`src/views/share/Community.vue`、`src/views/share/MeMcp.vue`。

-- =====================================================================
-- mcp-platform 初始化表结构（13 张表）
-- 约定：时间列由数据库默认值维护；状态类列统一用 lifecycle，不再混用多个状态列
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1、身份：用户
-- ---------------------------------------------------------------------
CREATE TABLE mcp_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username      VARCHAR(64)  NOT NULL COMMENT '登录用户名',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
    display_name  VARCHAR(64)  DEFAULT NULL COMMENT '显示名称',
    is_enabled    TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用：1 启用，0 禁用',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '后台用户';

-- ---------------------------------------------------------------------
-- 2、身份：角色（ADMIN 为内置角色，不可删除）
-- ---------------------------------------------------------------------
CREATE TABLE mcp_role (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '角色ID',
    role_code   VARCHAR(64) NOT NULL COMMENT '角色编码，如 ADMIN',
    role_name   VARCHAR(64) NOT NULL COMMENT '角色名称',
    description VARCHAR(255) DEFAULT NULL COMMENT '角色说明',
    is_builtin  TINYINT     NOT NULL DEFAULT 0 COMMENT '是否内置：1 内置不可删，0 业务自建',
    is_enabled  TINYINT     NOT NULL DEFAULT 1 COMMENT '是否启用：1 启用，0 禁用',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色';

-- ---------------------------------------------------------------------
-- 3、身份：用户-角色
-- ---------------------------------------------------------------------
CREATE TABLE mcp_user_role (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT      NOT NULL COMMENT '用户ID',
    role_code   VARCHAR(64) NOT NULL COMMENT '角色编码',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户与角色的关联';

-- ---------------------------------------------------------------------
-- 4、后台管理面：权限点字典（由代码常量在启动时幂等同步，代码是唯一事实源）
-- ---------------------------------------------------------------------
CREATE TABLE mcp_permission (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    perm_code   VARCHAR(64)  NOT NULL COMMENT '权限点编码，格式 资源:操作，如 user:read',
    resource    VARCHAR(32)  NOT NULL COMMENT '资源名，如 user',
    action      VARCHAR(16)  NOT NULL COMMENT '操作名，read 或 write',
    module      VARCHAR(32)  NOT NULL COMMENT '所属模块，用于后台菜单展示',
    description VARCHAR(255) DEFAULT NULL COMMENT '权限点说明',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_permission_code (perm_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '后台权限点字典';

-- ---------------------------------------------------------------------
-- 5、后台管理面：角色-权限点
-- ---------------------------------------------------------------------
CREATE TABLE mcp_role_permission (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   VARCHAR(64) NOT NULL COMMENT '角色编码',
    perm_code   VARCHAR(64) NOT NULL COMMENT '权限点编码',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_permission (role_code, perm_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色与后台权限点的关联';

-- ---------------------------------------------------------------------
-- 6、MCP 面：访问 Token（库中只存哈希，明文仅在创建时返回一次）
-- ---------------------------------------------------------------------
CREATE TABLE mcp_user_token (
    id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'Token ID',
    user_id        BIGINT      NOT NULL COMMENT '所属用户ID',
    token_name     VARCHAR(64) NOT NULL COMMENT 'Token 名称，便于用户识别用途',
    token_hash     CHAR(64)    NOT NULL COMMENT 'Token 的 sha256 十六进制值',
    token_prefix   VARCHAR(16) NOT NULL COMMENT 'Token 前 8 位，仅用于界面展示',
    expire_time    DATETIME    DEFAULT NULL COMMENT '过期时间，为空表示永不过期',
    last_used_time DATETIME    DEFAULT NULL COMMENT '最近一次调用时间',
    last_used_ip   VARCHAR(64) DEFAULT NULL COMMENT '最近一次调用来源IP',
    is_active      TINYINT     NOT NULL DEFAULT 1 COMMENT '是否可用：1 可用，0 已停用',
    create_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_token_hash (token_hash),
    KEY idx_token_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'MCP 访问 Token';

-- ---------------------------------------------------------------------
-- 7、MCP 面：Token 的能力子集（Token 可用能力 = 角色上限与该表的交集）
-- ---------------------------------------------------------------------
CREATE TABLE mcp_token_capability (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    token_id        BIGINT      NOT NULL COMMENT 'Token ID',
    capability_type VARCHAR(16) NOT NULL COMMENT '能力类型：TOOL/PROMPT/RESOURCE/SKILL',
    capability_code VARCHAR(64) NOT NULL COMMENT '能力编码',
    create_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_token_capability (token_id, capability_type, capability_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'Token 可用的能力子集';

-- ---------------------------------------------------------------------
-- 8、能力：统一能力主表（Tool/Prompt/Resource/Skill 四类共表，差异放在 definition）
-- ---------------------------------------------------------------------
CREATE TABLE mcp_capability (
    id                    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '能力ID',
    capability_type       VARCHAR(16)  NOT NULL COMMENT '能力类型：TOOL/PROMPT/RESOURCE/SKILL',
    capability_code       VARCHAR(64)  NOT NULL COMMENT '能力编码，MCP 客户端看到的名字',
    name                  VARCHAR(64)  NOT NULL COMMENT '能力名称',
    description           VARCHAR(512) DEFAULT NULL COMMENT '能力说明，会下发给 MCP 客户端',
    category              VARCHAR(32)  DEFAULT NULL COMMENT '分类，用于能力广场筛选',
    source                VARCHAR(16)  NOT NULL DEFAULT 'USER' COMMENT '来源：BUILTIN 内置（代码注册中心同步，不可编辑），USER 用户创建',
    definition            MEDIUMTEXT   DEFAULT NULL COMMENT '能力定义JSON，按类型不同结构（入参schema、DSL步骤、Prompt模板等）',
    lifecycle             VARCHAR(16)  NOT NULL DEFAULT 'DRAFT' COMMENT '生命周期：DRAFT 草稿/PUBLISHED 已发布/OFFLINE 已下线',
    visibility            VARCHAR(16)  NOT NULL DEFAULT 'PRIVATE' COMMENT '可见性：PRIVATE 私有/PUBLIC 公开到能力广场',
    owner_id              BIGINT       DEFAULT NULL COMMENT '创建人用户ID',
    rate_limit_per_minute INT          DEFAULT NULL COMMENT '每分钟调用上限，为空则用平台默认值',
    create_time           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_capability_code (capability_type, capability_code),
    KEY idx_capability_lifecycle (lifecycle),
    KEY idx_capability_visibility (visibility)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '统一能力主表';

-- ---------------------------------------------------------------------
-- 9、能力：角色-能力授权（角色是 MCP 能力的上限）
-- ---------------------------------------------------------------------
CREATE TABLE mcp_role_capability (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code       VARCHAR(64) NOT NULL COMMENT '角色编码',
    capability_type VARCHAR(16) NOT NULL COMMENT '能力类型：TOOL/PROMPT/RESOURCE/SKILL',
    capability_code VARCHAR(64) NOT NULL COMMENT '能力编码',
    create_time     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_capability (role_code, capability_type, capability_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色与能力的关联';

-- ---------------------------------------------------------------------
-- 10、能力：外部只读数据源
-- ---------------------------------------------------------------------
CREATE TABLE mcp_data_source (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '数据源ID',
    datasource_key    VARCHAR(64)  NOT NULL COMMENT '数据源编码，DSL 的 sql 步骤按它引用',
    name              VARCHAR(64)  NOT NULL COMMENT '数据源名称',
    db_type           VARCHAR(16)  NOT NULL DEFAULT 'MYSQL' COMMENT '数据库类型，目前支持 MYSQL',
    jdbc_url          VARCHAR(512) NOT NULL COMMENT 'JDBC 连接地址',
    username          VARCHAR(64)  NOT NULL COMMENT '连接账号，必须是只读账号',
    password_encrypted VARCHAR(512) NOT NULL COMMENT '加密后的密码，密钥来自环境变量',
    extra_jdbc_props  VARCHAR(512) DEFAULT NULL COMMENT '附加 JDBC 参数',
    description       VARCHAR(512) DEFAULT NULL COMMENT '数据源说明',
    lifecycle         VARCHAR(16)  NOT NULL DEFAULT 'DRAFT' COMMENT '生命周期：DRAFT/PUBLISHED/OFFLINE',
    last_operator_id  BIGINT       DEFAULT NULL COMMENT '最近操作人用户ID',
    create_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_datasource_key (datasource_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '外部只读数据源';

-- ---------------------------------------------------------------------
-- 11、能力：HTTP 请求配置（DSL 的 http 步骤只能引用这里，不允许内联 url）
-- ---------------------------------------------------------------------
CREATE TABLE mcp_request_config (
    id                 BIGINT        NOT NULL AUTO_INCREMENT COMMENT '请求配置ID',
    request_id         VARCHAR(64)   NOT NULL COMMENT '请求编码，DSL 的 http 步骤按它引用',
    name               VARCHAR(64)   NOT NULL COMMENT '请求名称',
    method             VARCHAR(8)    NOT NULL COMMENT 'HTTP 方法：GET/POST/PUT/DELETE',
    url                VARCHAR(1024) NOT NULL COMMENT '请求地址，支持 ${} 占位',
    headers            TEXT          DEFAULT NULL COMMENT '请求头JSON，敏感值加密存放',
    body_template      TEXT          DEFAULT NULL COMMENT '请求体模板',
    params_default     TEXT          DEFAULT NULL COMMENT '默认参数JSON',
    connect_timeout_ms INT           NOT NULL DEFAULT 3000 COMMENT '连接超时（毫秒）',
    read_timeout_ms    INT           NOT NULL DEFAULT 5000 COMMENT '读取超时（毫秒）',
    description        VARCHAR(512)  DEFAULT NULL COMMENT '请求说明',
    category           VARCHAR(32)   DEFAULT NULL COMMENT '分类',
    lifecycle          VARCHAR(16)   NOT NULL DEFAULT 'DRAFT' COMMENT '生命周期：DRAFT/PUBLISHED/OFFLINE',
    creator_id         BIGINT        DEFAULT NULL COMMENT '创建人用户ID',
    create_time        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_request_id (request_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'HTTP 请求配置';

-- ---------------------------------------------------------------------
-- 12、审计：调用日志（后台操作与 MCP 调用共用一张表，用 phase 区分）
-- ---------------------------------------------------------------------
CREATE TABLE mcp_audit_log (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    trace_id        VARCHAR(32)  DEFAULT NULL COMMENT '链路编号，与日志中的 traceId 一致',
    phase           VARCHAR(8)   NOT NULL COMMENT '来源：ADMIN 后台操作，MCP 能力调用',
    user_id         BIGINT       DEFAULT NULL COMMENT '操作人用户ID',
    user_name       VARCHAR(64)  DEFAULT NULL COMMENT '操作人用户名',
    token_id        BIGINT       DEFAULT NULL COMMENT 'MCP 调用使用的 Token ID',
    token_prefix    VARCHAR(16)  DEFAULT NULL COMMENT 'Token 前 8 位，便于定位是哪把 Token',
    capability_type VARCHAR(16)  DEFAULT NULL COMMENT '能力类型',
    capability_code VARCHAR(64)  DEFAULT NULL COMMENT '能力编码',
    capability_name VARCHAR(64)  DEFAULT NULL COMMENT '能力名称',
    action          VARCHAR(16)  DEFAULT NULL COMMENT '动作：list/call/get/read',
    request_params  TEXT         DEFAULT NULL COMMENT '请求参数，已脱敏并截断',
    response_summary TEXT        DEFAULT NULL COMMENT '响应摘要，已脱敏并截断',
    status          VARCHAR(16)  NOT NULL COMMENT '结果：SUCCESS/FAILED/DENIED',
    duration_ms     BIGINT       DEFAULT NULL COMMENT '耗时（毫秒）',
    error_code      VARCHAR(32)  DEFAULT NULL COMMENT '失败时的错误码',
    error_message   VARCHAR(512) DEFAULT NULL COMMENT '失败原因，已脱敏',
    client_ip       VARCHAR(64)  DEFAULT NULL COMMENT '调用方IP',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_audit_time (create_time),
    KEY idx_audit_user (user_id),
    KEY idx_audit_capability (capability_type, capability_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '调用审计日志';

-- ---------------------------------------------------------------------
-- 13、社区：公开能力点赞
-- ---------------------------------------------------------------------
CREATE TABLE mcp_community_like (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT      NOT NULL COMMENT '点赞用户ID',
    target_type VARCHAR(16) NOT NULL COMMENT '对象类型：TOOL/PROMPT/RESOURCE/SKILL',
    target_code VARCHAR(64) NOT NULL COMMENT '对象编码',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_community_like (user_id, target_type, target_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '公开能力点赞';

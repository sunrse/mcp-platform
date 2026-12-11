-- =====================================================================
-- mcp-platform 初始化数据
-- 说明：后台权限点与 ADMIN 的权限/能力授权由代码在启动时幂等同步（代码是唯一事实源），
--       这里只放"服务必须能启动"的最小数据：内置 ADMIN 角色 + 一个管理员账号。
-- =====================================================================

-- 内置 ADMIN 角色：不可删除、不可改编码（拥有全部后台权限点与全部 MCP 能力）
INSERT INTO mcp_role (role_code, role_name, description, is_builtin, is_enabled)
VALUES ('ADMIN', '超级管理员', '内置角色，拥有全部后台权限点与全部 MCP 能力，不可删除', 1, 1);

-- 初始管理员账号：admin / admin123（BCrypt 加密），首次登录后请立即修改密码
INSERT INTO mcp_user (username, password_hash, display_name, is_enabled)
VALUES ('admin', '$2a$10$zTIbVaTbm1MQiInjlJpXSuEJ1Jdln0F55rmVSsonTPY6MvrYu7n2C', '超级管理员', 1);

-- 把管理员账号挂到 ADMIN 角色
INSERT INTO mcp_user_role (user_id, role_code)
VALUES ((SELECT id FROM mcp_user WHERE username = 'admin'), 'ADMIN');

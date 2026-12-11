-- =====================================================================
-- 清理冗余：删权限点字典表、审计响应摘要死列，并移除已废弃的审计写权限点关联。
-- 权限点唯一事实源是代码常量 PermissionConstant.ALL，不再落库。
-- =====================================================================

-- 1、权限点字典表已无用途（角色编辑页改用代码常量映射）。
DROP TABLE IF EXISTS mcp_permission;

-- 2、审计响应摘要列从未被写入（代码里没有 set），删除死列。
ALTER TABLE mcp_audit_log
    DROP COLUMN response_summary;

-- 3、audit:write（清理审计日志）权限点无任何接口引用，清理已有的角色授权关联。
DELETE FROM mcp_role_permission
WHERE perm_code = 'audit:write';

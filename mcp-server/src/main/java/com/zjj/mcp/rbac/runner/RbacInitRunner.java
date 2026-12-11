package com.zjj.mcp.rbac.runner;

import com.zjj.mcp.rbac.constant.PermissionConstant;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.entity.McpRoleEntity;
import com.zjj.mcp.rbac.mapper.McpRoleMapper;
import com.zjj.mcp.rbac.mapper.McpRolePermissionMapper;
import com.zjj.mcp.rbac.pojo.PermissionDefine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * RBAC 启动同步任务。
 *
 * <p>代码里的权限点常量是唯一事实源：应用每次启动确保内置 ADMIN 角色存在并拥有全部权限点。
 * 同步过程可重复执行，不产生重复数据。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class RbacInitRunner implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(RbacInitRunner.class);

    @Autowired
    private McpRoleMapper roleMapper;

    @Autowired
    private McpRolePermissionMapper rolePermissionMapper;

    /**
     * 应用启动后确保内置 ADMIN 角色及其授权。
     *
     * @param args 启动参数
     */
    @Override
    public void run(ApplicationArguments args) {
        // 1、确保内置 ADMIN 角色存在（正常情况下由数据库迁移脚本创建）。
        McpRoleEntity adminRole = roleMapper.selectByRoleCode(RbacConstant.ADMIN_ROLE_CODE);
        if (adminRole == null) {
            McpRoleEntity newRole = new McpRoleEntity();
            newRole.setRoleCode(RbacConstant.ADMIN_ROLE_CODE);
            newRole.setRoleName("超级管理员");
            newRole.setDescription("内置角色，拥有全部后台权限点与全部 MCP 能力");
            newRole.setIsBuiltin(RbacConstant.FLAG_YES);
            newRole.setIsEnabled(RbacConstant.FLAG_YES);
            roleMapper.insert(newRole);
        }

        // 2、把全部权限点幂等补全给 ADMIN 角色（重复插入会被忽略）。
        for (PermissionDefine define : PermissionConstant.ALL) {
            rolePermissionMapper.insert(RbacConstant.ADMIN_ROLE_CODE, define.getPermCode());
        }
        logger.info("RBAC 启动同步完成：权限点 {} 个", PermissionConstant.ALL.size());
    }
}

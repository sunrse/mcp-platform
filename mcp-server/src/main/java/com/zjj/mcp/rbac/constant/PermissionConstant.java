package com.zjj.mcp.rbac.constant;

import com.zjj.mcp.rbac.pojo.PermissionDefine;

import java.util.List;

/**
 * 后台权限点常量。
 *
 * <p>权限点只覆盖后台管理面（/api/**），格式统一为「资源:操作」，每个资源只有读、写两个粒度。
 * 这里是权限点的唯一事实源，角色编辑页的权限点列表直接由本类映射得到。</p>
 *
 * <p>注意：MCP 能力面（/mcp）的判断走「角色能力上限 ∩ Token 能力子集」，不用这里的权限点。</p>
 *
 * @author zhoucx 2026/12/05
 */
public final class PermissionConstant {

    // 1、用户管理
    public static final String USER_READ = "user:read";
    public static final String USER_WRITE = "user:write";

    // 2、角色管理
    public static final String ROLE_READ = "role:read";
    public static final String ROLE_WRITE = "role:write";

    // 3、Token 管理
    public static final String TOKEN_READ = "token:read";
    public static final String TOKEN_WRITE = "token:write";

    // 4、能力管理
    public static final String CAPABILITY_READ = "capability:read";
    public static final String CAPABILITY_WRITE = "capability:write";

    // 5、数据源管理
    public static final String DATASOURCE_READ = "datasource:read";
    public static final String DATASOURCE_WRITE = "datasource:write";

    // 6、请求配置管理
    public static final String REQUEST_CONFIG_READ = "request-config:read";
    public static final String REQUEST_CONFIG_WRITE = "request-config:write";

    // 7、审计日志
    public static final String AUDIT_READ = "audit:read";

    // 8、能力广场
    public static final String COMMUNITY_READ = "community:read";
    public static final String COMMUNITY_WRITE = "community:write";

    /** 全部权限点定义，共 7 个资源 × 读/写 + 审计只读 = 15 个 */
    public static final List<PermissionDefine> ALL = List.of(
            new PermissionDefine(USER_READ, "user", "read", "用户管理", "查看用户列表与详情"),
            new PermissionDefine(USER_WRITE, "user", "write", "用户管理", "新增、修改、删除用户，分配角色，重置密码"),
            new PermissionDefine(ROLE_READ, "role", "read", "角色管理", "查看角色列表与已授权限点"),
            new PermissionDefine(ROLE_WRITE, "role", "write", "角色管理", "新增、修改、删除角色，调整角色权限"),
            new PermissionDefine(TOKEN_READ, "token", "read", "Token 管理", "查看 Token 列表与使用情况"),
            new PermissionDefine(TOKEN_WRITE, "token", "write", "Token 管理", "创建、停用、删除 Token"),
            new PermissionDefine(CAPABILITY_READ, "capability", "read", "能力管理", "查看 Tool/Prompt/Resource/Skill 能力"),
            new PermissionDefine(CAPABILITY_WRITE, "capability", "write", "能力管理", "新增、修改、删除、发布、下线能力"),
            new PermissionDefine(DATASOURCE_READ, "datasource", "read", "数据源管理", "查看数据源列表与详情"),
            new PermissionDefine(DATASOURCE_WRITE, "datasource", "write", "数据源管理", "新增、修改、删除数据源，执行连通性测试"),
            new PermissionDefine(REQUEST_CONFIG_READ, "request-config", "read", "请求配置", "查看 HTTP 请求配置"),
            new PermissionDefine(REQUEST_CONFIG_WRITE, "request-config", "write", "请求配置", "新增、修改、删除请求配置，执行试调"),
            new PermissionDefine(AUDIT_READ, "audit", "read", "审计日志", "查看与导出调用审计日志"),
            new PermissionDefine(COMMUNITY_READ, "community", "read", "能力广场", "浏览公开能力"),
            new PermissionDefine(COMMUNITY_WRITE, "community", "write", "能力广场", "点赞公开能力"));

    private PermissionConstant() {
    }
}

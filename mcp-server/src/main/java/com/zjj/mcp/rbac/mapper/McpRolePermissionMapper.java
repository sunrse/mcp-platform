package com.zjj.mcp.rbac.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色与权限点关联表数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpRolePermissionMapper {

    /**
     * 查询角色已授权的权限点编码。
     *
     * @param roleCode 角色编码
     * @return 权限点编码列表
     */
    @Select("select perm_code from mcp_role_permission where role_code = #{roleCode}")
    List<String> selectPermCodesByRoleCode(@Param("roleCode") String roleCode);

    /**
     * 给角色授予一个权限点（重复授予时忽略）。
     *
     * @param roleCode 角色编码
     * @param permCode 权限点编码
     * @return 影响行数
     */
    @Insert("insert ignore into mcp_role_permission(role_code, perm_code) values(#{roleCode}, #{permCode})")
    int insert(@Param("roleCode") String roleCode, @Param("permCode") String permCode);

    /**
     * 清空角色的全部权限点。
     *
     * @param roleCode 角色编码
     * @return 影响行数
     */
    @Delete("delete from mcp_role_permission where role_code = #{roleCode}")
    int deleteByRoleCode(@Param("roleCode") String roleCode);
}

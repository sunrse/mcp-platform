package com.zjj.mcp.rbac.mapper;

import com.zjj.mcp.rbac.entity.McpRoleEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 角色表数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpRoleMapper {

    /**
     * 查询全部角色，内置角色排在最前。
     *
     * @return 角色列表
     */
    @Select("select * from mcp_role order by is_builtin desc, id asc")
    List<McpRoleEntity> selectAll();

    /**
     * 按角色编码查询角色。
     *
     * @param roleCode 角色编码
     * @return 角色实体，不存在时返回 null
     */
    @Select("select * from mcp_role where role_code = #{roleCode}")
    McpRoleEntity selectByRoleCode(@Param("roleCode") String roleCode);

    /**
     * 按主键查询角色。
     *
     * @param id 角色ID
     * @return 角色实体，不存在时返回 null
     */
    @Select("select * from mcp_role where id = #{id}")
    McpRoleEntity selectById(@Param("id") Long id);

    /**
     * 新增角色。
     *
     * @param entity 角色实体
     * @return 影响行数
     */
    @Insert("insert into mcp_role(role_code, role_name, description, is_builtin, is_enabled) "
            + "values(#{roleCode}, #{roleName}, #{description}, #{isBuiltin}, #{isEnabled})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(McpRoleEntity entity);

    /**
     * 更新角色名称、说明与启用状态（角色编码创建后不可改）。
     *
     * @param entity 角色实体
     * @return 影响行数
     */
    @Update("update mcp_role set role_name = #{roleName}, description = #{description}, "
            + "is_enabled = #{isEnabled} where id = #{id}")
    int update(McpRoleEntity entity);

    /**
     * 删除角色。
     *
     * @param id 角色ID
     * @return 影响行数
     */
    @Delete("delete from mcp_role where id = #{id}")
    int deleteById(@Param("id") Long id);
}

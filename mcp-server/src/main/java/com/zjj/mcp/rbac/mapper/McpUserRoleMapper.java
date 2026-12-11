package com.zjj.mcp.rbac.mapper;

import com.zjj.mcp.rbac.entity.McpUserRoleEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户与角色关联表数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpUserRoleMapper {

    /**
     * 查询用户拥有的已启用角色编码。
     *
     * <p>只返回 is_enabled = 1 的角色，被禁用的角色不再参与权限判定与能力授权。</p>
     *
     * @param userId 用户ID
     * @return 角色编码列表
     */
    @Select("select ur.role_code from mcp_user_role ur "
            + "inner join mcp_role r on r.role_code = ur.role_code "
            + "where ur.user_id = #{userId} and r.is_enabled = 1")
    List<String> selectRoleCodesByUserId(@Param("userId") Long userId);

    /**
     * 批量查询多个用户拥有的已启用角色编码，避免分页时逐个用户查询。
     *
     * @param userIds 用户ID列表，调用方需保证非空
     * @return 用户与角色的关联行（含 userId 与 roleCode）
     */
    @Select("<script>select ur.user_id, ur.role_code from mcp_user_role ur "
            + "inner join mcp_role r on r.role_code = ur.role_code "
            + "where r.is_enabled = 1 and ur.user_id in "
            + "<foreach collection='userIds' item='uid' open='(' separator=',' close=')'>#{uid}</foreach>"
            + "</script>")
    List<McpUserRoleEntity> selectRoleCodesByUserIds(@Param("userIds") List<Long> userIds);

    /**
     * 给用户添加一个角色（重复添加时忽略）。
     *
     * @param userId   用户ID
     * @param roleCode 角色编码
     * @return 影响行数
     */
    @Insert("insert ignore into mcp_user_role(user_id, role_code) values(#{userId}, #{roleCode})")
    int insert(@Param("userId") Long userId, @Param("roleCode") String roleCode);

    /**
     * 清空用户的全部角色。
     *
     * @param userId 用户ID
     * @return 影响行数
     */
    @Delete("delete from mcp_user_role where user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);

    /**
     * 统计有多少用户使用了该角色。
     *
     * @param roleCode 角色编码
     * @return 用户数量
     */
    @Select("select count(*) from mcp_user_role where role_code = #{roleCode}")
    long countByRoleCode(@Param("roleCode") String roleCode);
}

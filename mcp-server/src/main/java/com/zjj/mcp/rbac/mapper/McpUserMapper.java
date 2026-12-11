package com.zjj.mcp.rbac.mapper;

import com.zjj.mcp.rbac.entity.McpUserEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户表数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpUserMapper {

    /**
     * 按用户名查询用户。
     *
     * @param username 用户名
     * @return 用户实体，不存在时返回 null
     */
    @Select("select * from mcp_user where username = #{username}")
    McpUserEntity selectByUsername(@Param("username") String username);

    /**
     * 按主键查询用户。
     *
     * @param id 用户ID
     * @return 用户实体，不存在时返回 null
     */
    @Select("select * from mcp_user where id = #{id}")
    McpUserEntity selectById(@Param("id") Long id);

    /**
     * 分页查询用户列表。
     *
     * @param keyword 用户名或显示名的模糊匹配关键字，可为 null
     * @param offset  起始行号
     * @param size    每页条数
     * @return 用户列表
     */
    @Select("<script>select * from mcp_user "
            + "<where><if test='keyword != null'>(username like concat('%', #{keyword}, '%') "
            + "or display_name like concat('%', #{keyword}, '%'))</if></where> "
            + "order by id desc limit #{offset}, #{size}</script>")
    List<McpUserEntity> selectPage(@Param("keyword") String keyword,
                                   @Param("offset") int offset,
                                   @Param("size") int size);

    /**
     * 统计符合条件的用户总数。
     *
     * @param keyword 用户名或显示名的模糊匹配关键字，可为 null
     * @return 用户总数
     */
    @Select("<script>select count(*) from mcp_user "
            + "<where><if test='keyword != null'>(username like concat('%', #{keyword}, '%') "
            + "or display_name like concat('%', #{keyword}, '%'))</if></where></script>")
    long countByKeyword(@Param("keyword") String keyword);

    /**
     * 新增用户。
     *
     * @param entity 用户实体
     * @return 影响行数
     */
    @Insert("insert into mcp_user(username, password_hash, display_name, is_enabled) "
            + "values(#{username}, #{passwordHash}, #{displayName}, #{isEnabled})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(McpUserEntity entity);

    /**
     * 更新用户的显示名与启用状态。
     *
     * @param entity 用户实体
     * @return 影响行数
     */
    @Update("update mcp_user set display_name = #{displayName}, is_enabled = #{isEnabled} where id = #{id}")
    int update(McpUserEntity entity);

    /**
     * 更新用户密码。
     *
     * @param id           用户ID
     * @param passwordHash 加密后的密码
     * @return 影响行数
     */
    @Update("update mcp_user set password_hash = #{passwordHash} where id = #{id}")
    int updatePassword(@Param("id") Long id, @Param("passwordHash") String passwordHash);

    /**
     * 删除用户。
     *
     * @param id 用户ID
     * @return 影响行数
     */
    @Delete("delete from mcp_user where id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 加锁查询全部启用状态的 ADMIN 用户ID。
     *
     * <p>用 {@code for update} 锁住这些行，让并发的「停用/删除管理员」串行化，
     * 防止两个请求各读到「还有另一个管理员」而同时放行、最终系统零管理员。</p>
     *
     * @return 启用状态的 ADMIN 用户ID列表
     */
    @Select("select u.id from mcp_user u "
            + "inner join mcp_user_role ur on ur.user_id = u.id "
            + "where ur.role_code = 'ADMIN' and u.is_enabled = 1 for update")
    List<Long> selectEnabledAdminIdsForUpdate();
}

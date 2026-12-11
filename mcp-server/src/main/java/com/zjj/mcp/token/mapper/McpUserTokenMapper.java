package com.zjj.mcp.token.mapper;

import com.zjj.mcp.token.entity.McpUserTokenEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * MCP 访问 Token 数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpUserTokenMapper {

    /**
     * 按主键查询 Token。
     *
     * @param id Token ID
     * @return Token 实体，不存在时返回 null
     */
    @Select("select * from mcp_user_token where id = #{id}")
    McpUserTokenEntity selectById(@Param("id") Long id);

    /**
     * 按明文哈希查询 Token，用于 MCP 请求的 Token 校验。
     *
     * @param tokenHash Token 明文的 sha256 十六进制值
     * @return Token 实体，不存在时返回 null
     */
    @Select("select * from mcp_user_token where token_hash = #{tokenHash}")
    McpUserTokenEntity selectByTokenHash(@Param("tokenHash") String tokenHash);

    /**
     * 查询全部 Token，可按所属用户过滤。
     *
     * @param userId 所属用户ID，为 null 表示不过滤
     * @return Token 列表，按创建时间倒序
     */
    @Select("<script>select * from mcp_user_token "
            + "<where><if test='userId != null'>and user_id = #{userId}</if></where>"
            + " order by id desc</script>")
    List<McpUserTokenEntity> selectList(@Param("userId") Long userId);

    /**
     * 新增 Token。
     *
     * @param entity Token 实体
     * @return 影响行数
     */
    @Insert("insert into mcp_user_token(user_id, token_name, token_hash, token_prefix, expire_time, is_active) "
            + "values(#{userId}, #{tokenName}, #{tokenHash}, #{tokenPrefix}, #{expireTime}, #{isActive})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(McpUserTokenEntity entity);

    /**
     * 修改 Token 的可用状态（停用/启用）。
     *
     * @param id       Token ID
     * @param isActive 是否可用：1 可用，0 停用
     * @return 影响行数
     */
    @Update("update mcp_user_token set is_active = #{isActive} where id = #{id}")
    int updateActive(@Param("id") Long id, @Param("isActive") Integer isActive);

    /**
     * 删除 Token。
     *
     * @param id Token ID
     * @return 影响行数
     */
    @Delete("delete from mcp_user_token where id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 删除某用户下的全部 Token（删除用户时调用）。
     *
     * @param userId 用户ID
     * @return 影响行数
     */
    @Delete("delete from mcp_user_token where user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);
}

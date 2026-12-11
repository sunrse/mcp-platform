package com.zjj.mcp.token.mapper;

import com.zjj.mcp.token.entity.McpTokenCapabilityEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * Token 能力子集数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpTokenCapabilityMapper {

    /**
     * 查询某个 Token 已勾选的全部能力。
     *
     * @param tokenId Token ID
     * @return 关系列表
     */
    @Select("select * from mcp_token_capability where token_id = #{tokenId} "
            + "order by capability_type asc, capability_code asc")
    List<McpTokenCapabilityEntity> selectByTokenId(@Param("tokenId") Long tokenId);

    /**
     * 批量查询多个 Token 已勾选的能力，避免列表页逐个 Token 查询。
     *
     * @param tokenIds Token ID 列表，调用方需保证非空
     * @return 关系列表
     */
    @Select("<script>select * from mcp_token_capability where token_id in "
            + "<foreach collection='tokenIds' item='tid' open='(' separator=',' close=')'>#{tid}</foreach>"
            + " order by token_id asc, capability_type asc, capability_code asc</script>")
    List<McpTokenCapabilityEntity> selectByTokenIds(@Param("tokenIds") List<Long> tokenIds);

    /**
     * 查询某个 Token 在某类型下已勾选的能力编码。
     *
     * @param tokenId        Token ID
     * @param capabilityType 能力类型
     * @return 能力编码列表
     */
    @Select("select capability_code from mcp_token_capability where token_id = #{tokenId} "
            + "and capability_type = #{capabilityType}")
    List<String> selectCodesByTokenAndType(@Param("tokenId") Long tokenId,
                                           @Param("capabilityType") String capabilityType);

    /**
     * 给 Token 勾选一个能力（重复勾选时忽略）。
     *
     * @param tokenId        Token ID
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @return 影响行数
     */
    @Insert("insert ignore into mcp_token_capability(token_id, capability_type, capability_code) "
            + "values(#{tokenId}, #{capabilityType}, #{capabilityCode})")
    int insert(@Param("tokenId") Long tokenId,
               @Param("capabilityType") String capabilityType,
               @Param("capabilityCode") String capabilityCode);

    /**
     * 清空某个 Token 的全部能力勾选。
     *
     * @param tokenId Token ID
     * @return 影响行数
     */
    @Delete("delete from mcp_token_capability where token_id = #{tokenId}")
    int deleteByTokenId(@Param("tokenId") Long tokenId);

    /**
     * 清空某用户下全部 Token 的能力勾选（删除用户时调用）。
     *
     * @param userId 用户ID
     * @return 影响行数
     */
    @Delete("delete from mcp_token_capability where token_id in "
            + "(select id from mcp_user_token where user_id = #{userId})")
    int deleteByUserId(@Param("userId") Long userId);

    /**
     * 清空某个能力在全部 Token 上的勾选（能力被删除时调用）。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @return 影响行数
     */
    @Delete("delete from mcp_token_capability where capability_type = #{capabilityType} "
            + "and capability_code = #{capabilityCode}")
    int deleteByCapability(@Param("capabilityType") String capabilityType,
                           @Param("capabilityCode") String capabilityCode);
}

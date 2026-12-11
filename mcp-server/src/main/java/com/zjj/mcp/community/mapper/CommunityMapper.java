package com.zjj.mcp.community.mapper;

import com.zjj.mcp.community.entity.McpCommunityLikeEntity;
import com.zjj.mcp.community.pojo.vo.CommunityCapabilityRes;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 能力广场数据访问接口：公开能力列表（带点赞数）与点赞记录读写。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface CommunityMapper {

    /**
     * 分页查询公开能力广场：已发布且可见性为 PUBLIC 的能力，按点赞数倒序。
     *
     * @param capabilityType 能力类型，可为 null
     * @param keyword        名称或编码的模糊匹配关键字，可为 null
     * @param offset         起始行号
     * @param size           每页条数
     * @return 公开能力列表（含点赞数）
     */
    @Select("<script>select c.capability_type, c.capability_code, c.name, c.description, c.category, c.definition, "
            + "coalesce(l.cnt, 0) as like_count from mcp_capability c "
            + "left join (select target_type, target_code, count(*) as cnt from mcp_community_like "
            + "group by target_type, target_code) l "
            + "on l.target_type = c.capability_type and l.target_code = c.capability_code "
            + "where c.lifecycle = 'PUBLISHED' and c.visibility = 'PUBLIC' "
            + "<if test='capabilityType != null'>and c.capability_type = #{capabilityType} </if>"
            + "<if test='keyword != null'>and (c.name like concat('%', #{keyword}, '%') "
            + "or c.capability_code like concat('%', #{keyword}, '%')) </if>"
            + "order by like_count desc, c.id desc limit #{offset}, #{size}</script>")
    List<CommunityCapabilityRes> selectPublicPage(@Param("capabilityType") String capabilityType,
                                                  @Param("keyword") String keyword,
                                                  @Param("offset") int offset,
                                                  @Param("size") int size);

    /**
     * 统计公开能力总数。
     *
     * @param capabilityType 能力类型，可为 null
     * @param keyword        名称或编码的模糊匹配关键字，可为 null
     * @return 公开能力总数
     */
    @Select("<script>select count(*) from mcp_capability c "
            + "where c.lifecycle = 'PUBLISHED' and c.visibility = 'PUBLIC' "
            + "<if test='capabilityType != null'>and c.capability_type = #{capabilityType} </if>"
            + "<if test='keyword != null'>and (c.name like concat('%', #{keyword}, '%') "
            + "or c.capability_code like concat('%', #{keyword}, '%')) </if></script>")
    long countPublic(@Param("capabilityType") String capabilityType, @Param("keyword") String keyword);

    /**
     * 点赞（已点过则忽略，靠唯一索引兜底）。
     *
     * @param userId     点赞用户ID
     * @param targetType 对象类型
     * @param targetCode 对象编码
     * @return 影响行数
     */
    @Insert("insert ignore into mcp_community_like(user_id, target_type, target_code) "
            + "values(#{userId}, #{targetType}, #{targetCode})")
    int insertIgnore(@Param("userId") Long userId,
                     @Param("targetType") String targetType,
                     @Param("targetCode") String targetCode);

    /**
     * 取消点赞。
     *
     * @param userId     点赞用户ID
     * @param targetType 对象类型
     * @param targetCode 对象编码
     * @return 影响行数
     */
    @Delete("delete from mcp_community_like where user_id = #{userId} "
            + "and target_type = #{targetType} and target_code = #{targetCode}")
    int deleteLike(@Param("userId") Long userId,
                   @Param("targetType") String targetType,
                   @Param("targetCode") String targetCode);

    /**
     * 查询某用户点过的全部赞，用于标记当前页的「我是否点过赞」。
     *
     * @param userId 用户ID
     * @return 点赞记录列表
     */
    @Select("select * from mcp_community_like where user_id = #{userId}")
    List<McpCommunityLikeEntity> selectByUser(@Param("userId") Long userId);
}

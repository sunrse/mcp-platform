package com.zjj.mcp.capability.mapper;

import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 统一能力表数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpCapabilityMapper {

    /**
     * 按主键查询能力。
     *
     * @param id 能力ID
     * @return 能力实体，不存在时返回 null
     */
    @Select("select * from mcp_capability where id = #{id}")
    McpCapabilityEntity selectById(@Param("id") Long id);

    /**
     * 按类型与编码查询能力。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @return 能力实体，不存在时返回 null
     */
    @Select("select * from mcp_capability where capability_type = #{capabilityType} and capability_code = #{capabilityCode}")
    McpCapabilityEntity selectByTypeAndCode(@Param("capabilityType") String capabilityType,
                                            @Param("capabilityCode") String capabilityCode);

    /**
     * 分页查询能力。
     *
     * @param capabilityType 能力类型，可为 null
     * @param keyword        名称或编码的模糊匹配关键字，可为 null
     * @param lifecycle      生命周期，可为 null
     * @param ownerId        创建人用户ID，可为 null（为 null 表示不按创建人过滤）
     * @param offset         起始行号
     * @param size           每页条数
     * @return 能力列表
     */
    @Select("<script>select * from mcp_capability "
            + "<where>"
            + "<if test='capabilityType != null'>and capability_type = #{capabilityType} </if>"
            + "<if test='lifecycle != null'>and lifecycle = #{lifecycle} </if>"
            + "<if test='ownerId != null'>and owner_id = #{ownerId} </if>"
            + "<if test='keyword != null'>and (name like concat('%', #{keyword}, '%') "
            + "or capability_code like concat('%', #{keyword}, '%'))</if>"
            + "</where> order by id desc limit #{offset}, #{size}</script>")
    List<McpCapabilityEntity> selectPage(@Param("capabilityType") String capabilityType,
                                         @Param("keyword") String keyword,
                                         @Param("lifecycle") String lifecycle,
                                         @Param("ownerId") Long ownerId,
                                         @Param("offset") int offset,
                                         @Param("size") int size);

    /**
     * 统计符合条件的能力总数。
     *
     * @param capabilityType 能力类型，可为 null
     * @param keyword        名称或编码的模糊匹配关键字，可为 null
     * @param lifecycle      生命周期，可为 null
     * @param ownerId        创建人用户ID，可为 null（为 null 表示不按创建人过滤）
     * @return 能力总数
     */
    @Select("<script>select count(*) from mcp_capability "
            + "<where>"
            + "<if test='capabilityType != null'>and capability_type = #{capabilityType} </if>"
            + "<if test='lifecycle != null'>and lifecycle = #{lifecycle} </if>"
            + "<if test='ownerId != null'>and owner_id = #{ownerId} </if>"
            + "<if test='keyword != null'>and (name like concat('%', #{keyword}, '%') "
            + "or capability_code like concat('%', #{keyword}, '%'))</if>"
            + "</where></script>")
    long countPage(@Param("capabilityType") String capabilityType,
                   @Param("keyword") String keyword,
                   @Param("lifecycle") String lifecycle,
                   @Param("ownerId") Long ownerId);

    /**
     * 查询某类型下全部已发布能力，供启动时注册到 MCP 服务端。
     *
     * @param capabilityType 能力类型
     * @return 能力列表
     */
    @Select("select * from mcp_capability where capability_type = #{capabilityType} and lifecycle = 'PUBLISHED' order by id asc")
    List<McpCapabilityEntity> selectPublishedByType(@Param("capabilityType") String capabilityType);

    /**
     * 查询这些角色的能力上限中已发布的能力（多个角色自动去重）。
     *
     * @param roleCodes 角色编码列表，调用方需保证非空
     * @return 能力列表
     */
    @Select("<script>select distinct c.* from mcp_capability c "
            + "inner join mcp_role_capability rc on rc.capability_type = c.capability_type "
            + "and rc.capability_code = c.capability_code "
            + "where c.lifecycle = 'PUBLISHED' and rc.role_code in "
            + "<foreach collection='roleCodes' item='roleCode' open='(' separator=',' close=')'>#{roleCode}</foreach>"
            + " order by c.capability_type asc, c.capability_code asc</script>")
    List<McpCapabilityEntity> selectPublishedByRoleCodes(@Param("roleCodes") List<String> roleCodes);

    /**
     * 新增能力。
     *
     * @param entity 能力实体
     * @return 影响行数
     */
    @Insert("insert into mcp_capability(capability_type, capability_code, name, description, category, source, "
            + "definition, lifecycle, visibility, owner_id, rate_limit_per_minute) "
            + "values(#{capabilityType}, #{capabilityCode}, #{name}, #{description}, #{category}, #{source}, "
            + "#{definition}, #{lifecycle}, #{visibility}, #{ownerId}, #{rateLimitPerMinute})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(McpCapabilityEntity entity);

    /**
     * 新增或更新内置能力（按类型与编码判重），供代码注册中心启动同步使用。
     *
     * <p>只同步名称、说明、分类与定义，保留表内已有的生命周期、可见性等字段。</p>
     *
     * @param entity 内置能力实体
     * @return 影响行数
     */
    @Insert("insert into mcp_capability(capability_type, capability_code, name, description, category, source, "
            + "definition, lifecycle, visibility, owner_id, rate_limit_per_minute) "
            + "values(#{capabilityType}, #{capabilityCode}, #{name}, #{description}, #{category}, #{source}, "
            + "#{definition}, #{lifecycle}, #{visibility}, #{ownerId}, #{rateLimitPerMinute}) "
            + "on duplicate key update name = values(name), description = values(description), "
            + "category = values(category), source = values(source), definition = values(definition)")
    int upsertBuiltin(McpCapabilityEntity entity);

    /**
     * 更新能力的名称、说明、分类、定义、可见性与限流（类型与编码不可改）。
     *
     * @param entity 能力实体
     * @return 影响行数
     */
    @Update("update mcp_capability set name = #{name}, description = #{description}, category = #{category}, "
            + "definition = #{definition}, visibility = #{visibility}, "
            + "rate_limit_per_minute = #{rateLimitPerMinute} where id = #{id}")
    int update(McpCapabilityEntity entity);

    /**
     * 更新能力生命周期。
     *
     * @param id        能力ID
     * @param lifecycle 目标生命周期
     * @return 影响行数
     */
    @Update("update mcp_capability set lifecycle = #{lifecycle} where id = #{id}")
    int updateLifecycle(@Param("id") Long id, @Param("lifecycle") String lifecycle);

    /**
     * 删除能力。
     *
     * @param id 能力ID
     * @return 影响行数
     */
    @Delete("delete from mcp_capability where id = #{id}")
    int deleteById(@Param("id") Long id);
}

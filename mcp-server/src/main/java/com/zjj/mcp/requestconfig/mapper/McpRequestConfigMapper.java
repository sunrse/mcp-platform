package com.zjj.mcp.requestconfig.mapper;

import com.zjj.mcp.requestconfig.entity.McpRequestConfigEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * HTTP 请求配置表数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpRequestConfigMapper {

    /**
     * 按主键查询请求配置。
     *
     * @param id 请求配置ID
     * @return 请求配置实体，不存在时返回 null
     */
    @Select("select * from mcp_request_config where id = #{id}")
    McpRequestConfigEntity selectById(@Param("id") Long id);

    /**
     * 按请求编码查询已发布的请求配置，供 DSL 的 http 步骤引用。
     *
     * @param requestId 请求编码
     * @return 请求配置实体，不存在时返回 null
     */
    @Select("select * from mcp_request_config where request_id = #{requestId}")
    McpRequestConfigEntity selectByRequestId(@Param("requestId") String requestId);

    /**
     * 分页查询请求配置。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为 null
     * @param lifecycle 生命周期，可为 null
     * @param offset    起始行号
     * @param size      每页条数
     * @return 请求配置列表
     */
    @Select("<script>select * from mcp_request_config "
            + "<where>"
            + "<if test='lifecycle != null'>and lifecycle = #{lifecycle} </if>"
            + "<if test='keyword != null'>and (name like concat('%', #{keyword}, '%') "
            + "or request_id like concat('%', #{keyword}, '%'))</if>"
            + "</where> order by id desc limit #{offset}, #{size}</script>")
    List<McpRequestConfigEntity> selectPage(@Param("keyword") String keyword,
                                            @Param("lifecycle") String lifecycle,
                                            @Param("offset") int offset,
                                            @Param("size") int size);

    /**
     * 统计符合条件的请求配置总数。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为 null
     * @param lifecycle 生命周期，可为 null
     * @return 请求配置总数
     */
    @Select("<script>select count(*) from mcp_request_config "
            + "<where>"
            + "<if test='lifecycle != null'>and lifecycle = #{lifecycle} </if>"
            + "<if test='keyword != null'>and (name like concat('%', #{keyword}, '%') "
            + "or request_id like concat('%', #{keyword}, '%'))</if>"
            + "</where></script>")
    long countPage(@Param("keyword") String keyword, @Param("lifecycle") String lifecycle);

    /**
     * 新增请求配置。
     *
     * @param entity 请求配置实体
     * @return 影响行数
     */
    @Insert("insert into mcp_request_config(request_id, name, method, url, headers, body_template, params_default, "
            + "connect_timeout_ms, read_timeout_ms, description, category, lifecycle, creator_id) "
            + "values(#{requestId}, #{name}, #{method}, #{url}, #{headers}, #{bodyTemplate}, #{paramsDefault}, "
            + "#{connectTimeoutMs}, #{readTimeoutMs}, #{description}, #{category}, #{lifecycle}, #{creatorId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(McpRequestConfigEntity entity);

    /**
     * 更新请求配置（请求编码创建后不可改）。
     *
     * @param entity 请求配置实体
     * @return 影响行数
     */
    @Update("update mcp_request_config set name = #{name}, method = #{method}, url = #{url}, headers = #{headers}, "
            + "body_template = #{bodyTemplate}, params_default = #{paramsDefault}, "
            + "connect_timeout_ms = #{connectTimeoutMs}, read_timeout_ms = #{readTimeoutMs}, "
            + "description = #{description}, category = #{category} where id = #{id}")
    int update(McpRequestConfigEntity entity);

    /**
     * 更新请求配置生命周期。
     *
     * @param id        请求配置ID
     * @param lifecycle 目标生命周期
     * @return 影响行数
     */
    @Update("update mcp_request_config set lifecycle = #{lifecycle} where id = #{id}")
    int updateLifecycle(@Param("id") Long id, @Param("lifecycle") String lifecycle);

    /**
     * 删除请求配置。
     *
     * @param id 请求配置ID
     * @return 影响行数
     */
    @Delete("delete from mcp_request_config where id = #{id}")
    int deleteById(@Param("id") Long id);
}

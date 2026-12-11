package com.zjj.mcp.datasource.mapper;

import com.zjj.mcp.datasource.entity.McpDataSourceEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 外部数据源表数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpDataSourceMapper {

    /**
     * 按主键查询数据源。
     *
     * @param id 数据源ID
     * @return 数据源实体，不存在时返回 null
     */
    @Select("select * from mcp_data_source where id = #{id}")
    McpDataSourceEntity selectById(@Param("id") Long id);

    /**
     * 按数据源编码查询数据源。
     *
     * @param datasourceKey 数据源编码
     * @return 数据源实体，不存在时返回 null
     */
    @Select("select * from mcp_data_source where datasource_key = #{datasourceKey}")
    McpDataSourceEntity selectByKey(@Param("datasourceKey") String datasourceKey);

    /**
     * 查询全部已发布的数据源，供内置工具 list_data_sources 使用。
     *
     * @return 已发布数据源列表
     */
    @Select("select * from mcp_data_source where lifecycle = 'PUBLISHED' order by id asc")
    List<McpDataSourceEntity> selectPublished();

    /**
     * 分页查询数据源。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为 null
     * @param lifecycle 生命周期，可为 null
     * @param offset    起始行号
     * @param size      每页条数
     * @return 数据源列表
     */
    @Select("<script>select * from mcp_data_source "
            + "<where>"
            + "<if test='lifecycle != null'>and lifecycle = #{lifecycle} </if>"
            + "<if test='keyword != null'>and (name like concat('%', #{keyword}, '%') "
            + "or datasource_key like concat('%', #{keyword}, '%'))</if>"
            + "</where> order by id desc limit #{offset}, #{size}</script>")
    List<McpDataSourceEntity> selectPage(@Param("keyword") String keyword,
                                         @Param("lifecycle") String lifecycle,
                                         @Param("offset") int offset,
                                         @Param("size") int size);

    /**
     * 统计符合条件的数据源总数。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为 null
     * @param lifecycle 生命周期，可为 null
     * @return 数据源总数
     */
    @Select("<script>select count(*) from mcp_data_source "
            + "<where>"
            + "<if test='lifecycle != null'>and lifecycle = #{lifecycle} </if>"
            + "<if test='keyword != null'>and (name like concat('%', #{keyword}, '%') "
            + "or datasource_key like concat('%', #{keyword}, '%'))</if>"
            + "</where></script>")
    long countPage(@Param("keyword") String keyword, @Param("lifecycle") String lifecycle);

    /**
     * 新增数据源。
     *
     * @param entity 数据源实体
     * @return 影响行数
     */
    @Insert("insert into mcp_data_source(datasource_key, name, db_type, jdbc_url, username, password_encrypted, "
            + "extra_jdbc_props, description, lifecycle, last_operator_id) "
            + "values(#{datasourceKey}, #{name}, #{dbType}, #{jdbcUrl}, #{username}, #{passwordEncrypted}, "
            + "#{extraJdbcProps}, #{description}, #{lifecycle}, #{lastOperatorId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(McpDataSourceEntity entity);

    /**
     * 更新数据源（数据源编码创建后不可改）。
     *
     * @param entity 数据源实体
     * @return 影响行数
     */
    @Update("update mcp_data_source set name = #{name}, db_type = #{dbType}, jdbc_url = #{jdbcUrl}, "
            + "username = #{username}, password_encrypted = #{passwordEncrypted}, "
            + "extra_jdbc_props = #{extraJdbcProps}, description = #{description}, "
            + "last_operator_id = #{lastOperatorId} where id = #{id}")
    int update(McpDataSourceEntity entity);

    /**
     * 更新数据源生命周期。
     *
     * @param id        数据源ID
     * @param lifecycle 目标生命周期
     * @return 影响行数
     */
    @Update("update mcp_data_source set lifecycle = #{lifecycle} where id = #{id}")
    int updateLifecycle(@Param("id") Long id, @Param("lifecycle") String lifecycle);

    /**
     * 删除数据源。
     *
     * @param id 数据源ID
     * @return 影响行数
     */
    @Delete("delete from mcp_data_source where id = #{id}")
    int deleteById(@Param("id") Long id);
}

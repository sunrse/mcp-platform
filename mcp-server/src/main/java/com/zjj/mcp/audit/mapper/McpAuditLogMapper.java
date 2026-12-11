package com.zjj.mcp.audit.mapper;

import com.zjj.mcp.audit.entity.McpAuditLogEntity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;

/**
 * 审计日志数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpAuditLogMapper {

    /**
     * 写入一条审计日志，创建时间由数据库默认值维护。
     *
     * @param entity 审计日志实体
     * @return 影响行数
     */
    @Insert("insert into mcp_audit_log(trace_id, phase, user_id, user_name, token_id, token_prefix, "
            + "capability_type, capability_code, capability_name, action, request_params, "
            + "status, duration_ms, error_code, error_message, client_ip) "
            + "values(#{traceId}, #{phase}, #{userId}, #{userName}, #{tokenId}, #{tokenPrefix}, "
            + "#{capabilityType}, #{capabilityCode}, #{capabilityName}, #{action}, #{requestParams}, "
            + "#{status}, #{durationMs}, #{errorCode}, #{errorMessage}, #{clientIp})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(McpAuditLogEntity entity);

    /**
     * 按条件分页查询审计日志，按 id 倒序。
     *
     * @param phase          来源，可为 null
     * @param userId         操作人用户ID，可为 null
     * @param capabilityType 能力类型，可为 null
     * @param capabilityCode 能力编码，可为 null
     * @param status         结果，可为 null
     * @param startTime      起始时间，可为 null
     * @param endTime        结束时间，可为 null
     * @param offset         起始行号
     * @param size           每页条数
     * @return 审计日志列表
     */
    @Select("<script>select * from mcp_audit_log "
            + "<where>"
            + "<if test='phase != null'>and phase = #{phase} </if>"
            + "<if test='userId != null'>and user_id = #{userId} </if>"
            + "<if test='capabilityType != null'>and capability_type = #{capabilityType} </if>"
            + "<if test='capabilityCode != null'>and capability_code = #{capabilityCode} </if>"
            + "<if test='status != null'>and status = #{status} </if>"
            + "<if test='startTime != null'>and create_time &gt;= #{startTime} </if>"
            + "<if test='endTime != null'>and create_time &lt;= #{endTime} </if>"
            + "</where> order by id desc limit #{offset}, #{size}</script>")
    List<McpAuditLogEntity> selectPage(@Param("phase") String phase,
                                       @Param("userId") Long userId,
                                       @Param("capabilityType") String capabilityType,
                                       @Param("capabilityCode") String capabilityCode,
                                       @Param("status") String status,
                                       @Param("startTime") Date startTime,
                                       @Param("endTime") Date endTime,
                                       @Param("offset") int offset,
                                       @Param("size") int size);

    /**
     * 统计符合条件的审计日志总数。
     *
     * @param phase          来源，可为 null
     * @param userId         操作人用户ID，可为 null
     * @param capabilityType 能力类型，可为 null
     * @param capabilityCode 能力编码，可为 null
     * @param status         结果，可为 null
     * @param startTime      起始时间，可为 null
     * @param endTime        结束时间，可为 null
     * @return 审计日志总数
     */
    @Select("<script>select count(*) from mcp_audit_log "
            + "<where>"
            + "<if test='phase != null'>and phase = #{phase} </if>"
            + "<if test='userId != null'>and user_id = #{userId} </if>"
            + "<if test='capabilityType != null'>and capability_type = #{capabilityType} </if>"
            + "<if test='capabilityCode != null'>and capability_code = #{capabilityCode} </if>"
            + "<if test='status != null'>and status = #{status} </if>"
            + "<if test='startTime != null'>and create_time &gt;= #{startTime} </if>"
            + "<if test='endTime != null'>and create_time &lt;= #{endTime} </if>"
            + "</where></script>")
    long countPage(@Param("phase") String phase,
                   @Param("userId") Long userId,
                   @Param("capabilityType") String capabilityType,
                   @Param("capabilityCode") String capabilityCode,
                   @Param("status") String status,
                   @Param("startTime") Date startTime,
                   @Param("endTime") Date endTime);
}

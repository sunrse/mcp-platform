package com.zjj.mcp.capability.mapper;

import com.zjj.mcp.capability.entity.McpRoleCapabilityEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色与能力关联表数据访问接口。
 *
 * @author zhoucx 2026/12/05
 */
@Mapper
public interface McpRoleCapabilityMapper {

    /**
     * 查询角色已授权的全部能力。
     *
     * @param roleCode 角色编码
     * @return 角色能力关系列表
     */
    @Select("select * from mcp_role_capability where role_code = #{roleCode} order by capability_type asc, capability_code asc")
    List<McpRoleCapabilityEntity> selectByRoleCode(@Param("roleCode") String roleCode);

    /**
     * 查询这些角色在某类型下的全部能力编码（多个角色自动去重）。
     *
     * @param capabilityType 能力类型
     * @param roleCodes      角色编码列表，调用方需保证非空
     * @return 能力编码列表
     */
    @Select("<script>select distinct capability_code from mcp_role_capability "
            + "where capability_type = #{capabilityType} and role_code in "
            + "<foreach collection='roleCodes' item='roleCode' open='(' separator=',' close=')'>#{roleCode}</foreach>"
            + "</script>")
    List<String> selectCodesByRoleCodes(@Param("capabilityType") String capabilityType,
                                        @Param("roleCodes") List<String> roleCodes);

    /**
     * 给角色授权一个能力（重复授权时忽略）。
     *
     * @param roleCode       角色编码
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @return 影响行数
     */
    @Insert("insert ignore into mcp_role_capability(role_code, capability_type, capability_code) "
            + "values(#{roleCode}, #{capabilityType}, #{capabilityCode})")
    int insert(@Param("roleCode") String roleCode,
               @Param("capabilityType") String capabilityType,
               @Param("capabilityCode") String capabilityCode);

    /**
     * 清空角色的全部能力授权。
     *
     * @param roleCode 角色编码
     * @return 影响行数
     */
    @Delete("delete from mcp_role_capability where role_code = #{roleCode}")
    int deleteByRoleCode(@Param("roleCode") String roleCode);

    /**
     * 清空某个能力在全部角色上的授权（能力被删除时调用）。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @return 影响行数
     */
    @Delete("delete from mcp_role_capability where capability_type = #{capabilityType} "
            + "and capability_code = #{capabilityCode}")
    int deleteByCapability(@Param("capabilityType") String capabilityType,
                           @Param("capabilityCode") String capabilityCode);
}

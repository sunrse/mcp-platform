package com.zjj.mcp.community.service;

import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.community.pojo.vo.CommunityCapabilityRes;

/**
 * 能力广场业务接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface CommunityService {

    /**
     * 分页查询公开能力广场，按点赞数倒序。
     *
     * @param capabilityType 能力类型，可为空
     * @param keyword        名称或编码的模糊匹配关键字，可为空
     * @param page           页码，从 1 开始
     * @param size           每页条数
     * @return 公开能力分页结果
     */
    PageResult<CommunityCapabilityRes> pagePublicCapabilities(String capabilityType, String keyword,
                                                             int page, int size);

    /**
     * 点赞一个公开能力，重复点赞无副作用。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     */
    void like(String capabilityType, String capabilityCode);

    /**
     * 取消点赞一个公开能力，未点过赞也无副作用。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     */
    void unlike(String capabilityType, String capabilityCode);
}

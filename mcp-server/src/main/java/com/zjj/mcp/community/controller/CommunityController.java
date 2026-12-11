package com.zjj.mcp.community.controller;

import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.community.pojo.vo.CommunityCapabilityRes;
import com.zjj.mcp.community.service.CommunityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台能力广场接口。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/community")
public class CommunityController {

    @Autowired
    private CommunityService communityService;

    /**
     * 分页浏览公开能力广场，按点赞数倒序。
     *
     * @param capabilityType 能力类型，可为空
     * @param keyword        名称或编码的模糊匹配关键字，可为空
     * @param page           页码，从 1 开始
     * @param size           每页条数
     * @return 公开能力分页结果
     */
    @GetMapping("/capabilities")
    public ApiResponse<PageResult<CommunityCapabilityRes>> pagePublicCapabilities(
            @RequestParam(required = false) String capabilityType,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(communityService.pagePublicCapabilities(capabilityType, keyword, page, size));
    }

    /**
     * 点赞一个公开能力。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @return 空成功响应
     */
    @PostMapping("/capabilities/{capabilityType}/{capabilityCode}/like")
    public ApiResponse<Void> like(@PathVariable String capabilityType, @PathVariable String capabilityCode) {
        communityService.like(capabilityType, capabilityCode);
        return ApiResponse.success();
    }

    /**
     * 取消点赞一个公开能力。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @return 空成功响应
     */
    @DeleteMapping("/capabilities/{capabilityType}/{capabilityCode}/like")
    public ApiResponse<Void> unlike(@PathVariable String capabilityType, @PathVariable String capabilityCode) {
        communityService.unlike(capabilityType, capabilityCode);
        return ApiResponse.success();
    }
}

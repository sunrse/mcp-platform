package com.zjj.mcp.capability.controller;

import com.zjj.mcp.capability.pojo.dto.CapabilitySaveReq;
import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.capability.service.CapabilityService;
import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.PageResult;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台能力管理接口。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/capabilities")
public class CapabilityController {

    @Autowired
    private CapabilityService capabilityService;

    /**
     * 分页查询能力。
     *
     * @param capabilityType 能力类型，可为空
     * @param keyword        名称或编码的模糊匹配关键字，可为空
     * @param lifecycle      生命周期，可为空
     * @param page           页码，从 1 开始
     * @param size           每页条数
     * @return 能力分页结果
     */
    @GetMapping
    public ApiResponse<PageResult<CapabilityRes>> pageCapabilities(
            @RequestParam(required = false) String capabilityType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String lifecycle,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(capabilityService.pageCapabilities(capabilityType, keyword, lifecycle, page, size));
    }

    /**
     * 查询能力详情。
     *
     * @param id 能力ID
     * @return 能力详情
     */
    @GetMapping("/{id}")
    public ApiResponse<CapabilityRes> getCapability(@PathVariable Long id) {
        return ApiResponse.success(capabilityService.getCapability(id));
    }

    /**
     * 新增能力。
     *
     * @param req 能力保存请求
     * @return 新增后的能力详情
     */
    @PostMapping
    public ApiResponse<CapabilityRes> createCapability(@Valid @RequestBody CapabilitySaveReq req) {
        return ApiResponse.success(capabilityService.createCapability(req));
    }

    /**
     * 修改能力。
     *
     * @param id  能力ID
     * @param req 能力保存请求
     * @return 修改后的能力详情
     */
    @PutMapping("/{id}")
    public ApiResponse<CapabilityRes> updateCapability(@PathVariable Long id, @Valid @RequestBody CapabilitySaveReq req) {
        return ApiResponse.success(capabilityService.updateCapability(id, req));
    }

    /**
     * 发布能力。
     *
     * @param id 能力ID
     * @return 空成功响应
     */
    @PostMapping("/{id}/publish")
    public ApiResponse<Void> publishCapability(@PathVariable Long id) {
        capabilityService.publishCapability(id);
        return ApiResponse.success();
    }

    /**
     * 下线能力。
     *
     * @param id 能力ID
     * @return 空成功响应
     */
    @PostMapping("/{id}/offline")
    public ApiResponse<Void> offlineCapability(@PathVariable Long id) {
        capabilityService.offlineCapability(id);
        return ApiResponse.success();
    }

    /**
     * 删除能力。
     *
     * @param id 能力ID
     * @return 空成功响应
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteCapability(@PathVariable Long id) {
        capabilityService.deleteCapability(id);
        return ApiResponse.success();
    }
}

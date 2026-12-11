package com.zjj.mcp.me.controller;

import com.zjj.mcp.capability.pojo.dto.CapabilitySaveReq;
import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.capability.service.CapabilityService;
import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.security.LoginUserContext;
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
 * 用户自助「创作空间」接口：管理自己创建的能力。
 *
 * <p>只要求登录、不需要后台权限点；所有增删改都限定在「自己创建的能力」上，
 * 能力的类型、编码、生命周期等规则与后台能力管理完全一致（复用 CapabilityService）。</p>
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/me/studio/capabilities")
public class MeStudioController {

    @Autowired
    private CapabilityService capabilityService;

    /**
     * 分页查询当前登录人创建的能力。
     *
     * @param capabilityType 能力类型，可为空
     * @param keyword        名称或编码的模糊匹配关键字，可为空
     * @param lifecycle      生命周期，可为空
     * @param page           页码，从 1 开始
     * @param size           每页条数
     * @return 能力分页结果
     */
    @GetMapping
    public ApiResponse<PageResult<CapabilityRes>> pageMyCapabilities(
            @RequestParam(required = false) String capabilityType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String lifecycle,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(capabilityService.pageMyCapabilities(capabilityType, keyword, lifecycle, page, size));
    }

    /**
     * 查询自己创建的能力详情。
     *
     * @param id 能力ID
     * @return 能力详情
     */
    @GetMapping("/{id}")
    public ApiResponse<CapabilityRes> getMyCapability(@PathVariable Long id) {
        capabilityService.requireCapabilityOwner(id, currentUserId());
        return ApiResponse.success(capabilityService.getCapability(id));
    }

    /**
     * 新增能力，创建人固定为当前登录人，初始为草稿。
     *
     * @param req 能力保存请求
     * @return 新增后的能力详情
     */
    @PostMapping
    public ApiResponse<CapabilityRes> createMyCapability(@Valid @RequestBody CapabilitySaveReq req) {
        return ApiResponse.success(capabilityService.createCapability(req));
    }

    /**
     * 修改自己创建的能力。
     *
     * @param id  能力ID
     * @param req 能力保存请求
     * @return 修改后的能力详情
     */
    @PutMapping("/{id}")
    public ApiResponse<CapabilityRes> updateMyCapability(@PathVariable Long id, @Valid @RequestBody CapabilitySaveReq req) {
        capabilityService.requireCapabilityOwner(id, currentUserId());
        return ApiResponse.success(capabilityService.updateCapability(id, req));
    }

    /**
     * 发布自己创建的能力。
     *
     * @param id 能力ID
     * @return 空成功响应
     */
    @PostMapping("/{id}/publish")
    public ApiResponse<Void> publishMyCapability(@PathVariable Long id) {
        capabilityService.requireCapabilityOwner(id, currentUserId());
        capabilityService.publishCapability(id);
        return ApiResponse.success();
    }

    /**
     * 下线自己创建的能力。
     *
     * @param id 能力ID
     * @return 空成功响应
     */
    @PostMapping("/{id}/offline")
    public ApiResponse<Void> offlineMyCapability(@PathVariable Long id) {
        capabilityService.requireCapabilityOwner(id, currentUserId());
        capabilityService.offlineCapability(id);
        return ApiResponse.success();
    }

    /**
     * 删除自己创建的能力。
     *
     * @param id 能力ID
     * @return 空成功响应
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteMyCapability(@PathVariable Long id) {
        capabilityService.requireCapabilityOwner(id, currentUserId());
        capabilityService.deleteCapability(id);
        return ApiResponse.success();
    }

    /**
     * 取当前登录人ID，未登录直接 401。
     *
     * @return 当前登录人ID
     */
    private Long currentUserId() {
        Long userId = LoginUserContext.currentUserId();
        if (userId == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }
        return userId;
    }
}

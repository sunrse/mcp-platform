package com.zjj.mcp.capability.service;

import com.zjj.mcp.capability.pojo.dto.CapabilitySaveReq;
import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.common.apires.PageResult;

/**
 * 能力管理业务接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface CapabilityService {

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
    PageResult<CapabilityRes> pageCapabilities(String capabilityType, String keyword, String lifecycle, int page, int size);

    /**
     * 查询能力详情。
     *
     * @param id 能力ID
     * @return 能力详情
     */
    CapabilityRes getCapability(Long id);

    /**
     * 新增能力，初始为草稿状态。
     *
     * @param req 能力保存请求
     * @return 新增后的能力详情
     */
    CapabilityRes createCapability(CapabilitySaveReq req);

    /**
     * 修改能力，只有草稿或已下线状态可以修改。
     *
     * @param id  能力ID
     * @param req 能力保存请求
     * @return 修改后的能力详情
     */
    CapabilityRes updateCapability(Long id, CapabilitySaveReq req);

    /**
     * 发布能力（草稿/已下线 → 已发布）。
     *
     * @param id 能力ID
     */
    void publishCapability(Long id);

    /**
     * 下线能力（已发布 → 已下线）。
     *
     * @param id 能力ID
     */
    void offlineCapability(Long id);

    /**
     * 删除能力，只有草稿或已下线状态可以删除。
     *
     * @param id 能力ID
     */
    void deleteCapability(Long id);

    /**
     * 分页查询当前登录人创建的能力（创作空间用）。
     *
     * @param capabilityType 能力类型，可为空
     * @param keyword        名称或编码的模糊匹配关键字，可为空
     * @param lifecycle      生命周期，可为空
     * @param page           页码，从 1 开始
     * @param size           每页条数
     * @return 能力分页结果
     */
    PageResult<CapabilityRes> pageMyCapabilities(String capabilityType, String keyword, String lifecycle,
                                                 int page, int size);

    /**
     * 校验能力由该用户创建，否则抛 403。用户自助编辑/发布/删除自己的能力前调用。
     *
     * @param id     能力ID
     * @param userId 期望的创建人用户ID
     */
    void requireCapabilityOwner(Long id, Long userId);
}

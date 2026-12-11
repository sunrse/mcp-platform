package com.zjj.mcp.community.service.impl;

import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.community.entity.McpCommunityLikeEntity;
import com.zjj.mcp.community.mapper.CommunityMapper;
import com.zjj.mcp.community.pojo.vo.CommunityCapabilityRes;
import com.zjj.mcp.community.service.CommunityService;
import com.zjj.mcp.security.LoginUserContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 能力广场业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class CommunityServiceImpl implements CommunityService {

    /** 每页最多允许查询的条数，防止一次拉全表 */
    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private CommunityMapper communityMapper;

    @Autowired
    private McpCapabilityMapper capabilityMapper;

    /**
     * 分页查询公开能力广场，按点赞数倒序，并标记当前用户是否已点赞。
     *
     * @param capabilityType 能力类型，可为空
     * @param keyword        名称或编码的模糊匹配关键字，可为空
     * @param page           页码，从 1 开始
     * @param size           每页条数
     * @return 公开能力分页结果
     */
    @Override
    public PageResult<CommunityCapabilityRes> pagePublicCapabilities(String capabilityType, String keyword,
                                                                    int page, int size) {
        // 1、校验并纠正分页参数，整理查询条件。
        int safePage = page < 1 ? 1 : page;
        int safeSize = size < 1 ? 10 : Math.min(size, MAX_PAGE_SIZE);
        String safeType = isEmpty(capabilityType) ? null : capabilityType.trim().toUpperCase();
        String safeKeyword = isEmpty(keyword) ? null : keyword.trim();

        // 2、查总数与当前页数据。
        long total = communityMapper.countPublic(safeType, safeKeyword);
        List<CommunityCapabilityRes> list = communityMapper.selectPublicPage(safeType, safeKeyword,
                (safePage - 1) * safeSize, safeSize);

        // 3、标记当前登录用户是否已点赞（一次查全部，避免逐条查库）。
        markLikedByMe(list);
        return new PageResult<CommunityCapabilityRes>(total, list);
    }

    /**
     * 点赞一个公开能力，重复点赞无副作用。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     */
    @Override
    public void like(String capabilityType, String capabilityCode) {
        String type = requirePublicCapability(capabilityType, capabilityCode).getCapabilityType();
        communityMapper.insertIgnore(LoginUserContext.currentUserId(), type, capabilityCode.trim());
    }

    /**
     * 取消点赞一个公开能力，未点过赞也无副作用。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     */
    @Override
    public void unlike(String capabilityType, String capabilityCode) {
        String type = requirePublicCapability(capabilityType, capabilityCode).getCapabilityType();
        communityMapper.deleteLike(LoginUserContext.currentUserId(), type, capabilityCode.trim());
    }

    /**
     * 标记列表中各项当前用户是否已点赞。
     *
     * @param list 公开能力列表
     */
    private void markLikedByMe(List<CommunityCapabilityRes> list) {
        Set<String> likedKeys = new HashSet<String>();
        Long userId = LoginUserContext.currentUserId();
        if (userId != null) {
            for (McpCommunityLikeEntity like : communityMapper.selectByUser(userId)) {
                likedKeys.add(like.getTargetType() + ":" + like.getTargetCode());
            }
        }
        for (CommunityCapabilityRes res : list) {
            res.setLikedByMe(likedKeys.contains(res.getCapabilityType() + ":" + res.getCapabilityCode()));
        }
    }

    /**
     * 校验能力存在且是已发布的公开能力，返回其规范化后的实体。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @return 能力实体
     */
    private McpCapabilityEntity requirePublicCapability(String capabilityType, String capabilityCode) {
        if (isEmpty(capabilityType) || isEmpty(capabilityCode)) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "能力类型与编码不能为空");
        }
        String type = capabilityType.trim().toUpperCase();
        McpCapabilityEntity capability = capabilityMapper.selectByTypeAndCode(type, capabilityCode.trim());
        if (capability == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }
        if (!CapabilityConstant.LIFECYCLE_PUBLISHED.equals(capability.getLifecycle())
                || !CapabilityConstant.VISIBILITY_PUBLIC.equals(capability.getVisibility())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只能点赞已发布的公开能力");
        }
        return capability;
    }

    /**
     * 判断字符串是否为空。
     *
     * @param value 字符串
     * @return true 表示为空
     */
    private boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }
}

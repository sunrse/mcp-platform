package com.zjj.mcp.token.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.SecureUtil;
import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import com.zjj.mcp.capability.pojo.CapabilityRef;
import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.entity.McpUserEntity;
import com.zjj.mcp.rbac.mapper.McpUserMapper;
import com.zjj.mcp.rbac.mapper.McpUserRoleMapper;
import com.zjj.mcp.token.entity.McpTokenCapabilityEntity;
import com.zjj.mcp.token.entity.McpUserTokenEntity;
import com.zjj.mcp.token.mapper.McpTokenCapabilityMapper;
import com.zjj.mcp.token.mapper.McpUserTokenMapper;
import com.zjj.mcp.token.pojo.dto.TokenCreateReq;
import com.zjj.mcp.token.pojo.vo.TokenCreateRes;
import com.zjj.mcp.token.pojo.vo.TokenRes;
import com.zjj.mcp.token.service.TokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * MCP Token 管理业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class TokenServiceImpl implements TokenService {

    /** Token 明文前缀，便于在日志与界面里一眼认出 */
    private static final String TOKEN_PREFIX = "mcp_";

    /** 明文里用于展示的前缀长度 */
    private static final int DISPLAY_PREFIX_LENGTH = 8;

    @Autowired
    private McpUserTokenMapper userTokenMapper;

    @Autowired
    private McpTokenCapabilityMapper tokenCapabilityMapper;

    @Autowired
    private McpCapabilityMapper capabilityMapper;

    @Autowired
    private McpUserMapper userMapper;

    @Autowired
    private McpUserRoleMapper userRoleMapper;

    /**
     * 查询 Token 列表。
     *
     * @param userId 所属用户ID，为 null 表示查全部
     * @return Token 列表
     */
    @Override
    public List<TokenRes> listTokens(Long userId) {
        // 1、查询 Token。
        List<McpUserTokenEntity> entityList = userTokenMapper.selectList(userId);
        List<TokenRes> resList = new ArrayList<TokenRes>();
        if (entityList.isEmpty()) {
            return resList;
        }

        // 2、一次性查出这批 Token 的能力勾选，避免逐个 Token 查询（N+1）。
        List<Long> tokenIds = new ArrayList<Long>();
        for (McpUserTokenEntity entity : entityList) {
            tokenIds.add(entity.getId());
        }
        Map<Long, List<CapabilityRef>> capabilityMap = new HashMap<Long, List<CapabilityRef>>();
        for (McpTokenCapabilityEntity relation : tokenCapabilityMapper.selectByTokenIds(tokenIds)) {
            capabilityMap.computeIfAbsent(relation.getTokenId(), key -> new ArrayList<CapabilityRef>())
                    .add(new CapabilityRef(relation.getCapabilityType(), relation.getCapabilityCode()));
        }

        // 3、转换成响应并补上能力勾选。
        for (McpUserTokenEntity entity : entityList) {
            TokenRes res = convertToRes(entity);
            List<CapabilityRef> capabilities = capabilityMap.get(entity.getId());
            res.setCapabilities(capabilities == null ? new ArrayList<CapabilityRef>() : capabilities);
            resList.add(res);
        }
        return resList;
    }

    /**
     * 创建 Token，明文只在返回里出现一次。
     *
     * @param req 创建请求
     * @return 含明文与展示信息的响应
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public TokenCreateRes createToken(TokenCreateReq req) {
        // 1、确认所属用户存在。
        McpUserEntity user = userMapper.selectById(req.getUserId());
        if (user == null) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "所属用户不存在");
        }

        // 2、校验勾选的能力必须落在该用户角色能力上限之内。
        List<CapabilityRef> capabilities = req.getCapabilities() == null ? new ArrayList<CapabilityRef>() : req.getCapabilities();
        checkWithinRoleLimit(user.getId(), capabilities);

        // 3、生成明文，库里只存 sha256 哈希与前 8 位前缀。
        String plainText = TOKEN_PREFIX + IdUtil.fastSimpleUUID();
        McpUserTokenEntity entity = new McpUserTokenEntity();
        entity.setUserId(user.getId());
        entity.setTokenName(req.getTokenName().trim());
        entity.setTokenHash(SecureUtil.sha256(plainText));
        entity.setTokenPrefix(plainText.substring(0, DISPLAY_PREFIX_LENGTH));
        entity.setExpireTime(req.getExpireTime());
        entity.setIsActive(RbacConstant.FLAG_YES);
        userTokenMapper.insert(entity);

        // 4、保存 Token 的能力勾选。
        for (CapabilityRef capability : capabilities) {
            tokenCapabilityMapper.insert(entity.getId(), capability.getCapabilityType(), capability.getCapabilityCode());
        }

        // 5、返回明文与展示信息（明文仅此一次）。
        TokenCreateRes res = new TokenCreateRes();
        res.setTokenPlainText(plainText);
        TokenRes tokenRes = convertToRes(entity);
        tokenRes.setCapabilities(capabilities);
        res.setToken(tokenRes);
        return res;
    }

    /**
     * 启用或停用 Token。
     *
     * @param id       Token ID
     * @param isActive 是否可用：1 可用，0 停用
     */
    @Override
    public void updateTokenActive(Long id, Integer isActive) {
        // 1、确认 Token 存在。
        requireToken(id);

        // 2、更新可用状态。
        userTokenMapper.updateActive(id, isActive);
    }

    /**
     * 删除 Token 及其能力勾选。
     *
     * @param id Token ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteToken(Long id) {
        // 1、确认 Token 存在。
        requireToken(id);

        // 2、先清理能力勾选，再删 Token。
        tokenCapabilityMapper.deleteByTokenId(id);
        userTokenMapper.deleteById(id);
    }

    /**
     * 查询某用户的候选能力（= 该用户角色能力上限），用于创建 Token 时勾选。
     *
     * @param userId 用户ID
     * @return 候选能力列表
     */
    @Override
    public List<CapabilityRes> candidateCapabilities(Long userId) {
        // 1、查出用户拥有的已启用角色，没有角色则没有候选能力。
        List<String> roleCodes = userRoleMapper.selectRoleCodesByUserId(userId);
        if (roleCodes.isEmpty()) {
            return new ArrayList<CapabilityRes>();
        }

        // 2、内置 ADMIN 角色的候选能力是全部已发布能力。
        if (roleCodes.contains(RbacConstant.ADMIN_ROLE_CODE)) {
            List<CapabilityRes> all = new ArrayList<CapabilityRes>();
            for (String type : CapabilityConstant.ALL_TYPES) {
                for (McpCapabilityEntity entity : capabilityMapper.selectPublishedByType(type)) {
                    all.add(CapabilityRes.fromEntity(entity));
                }
            }
            return all;
        }

        // 3、其它角色取"已发布 ∩ 角色授权"的能力。
        List<CapabilityRes> resList = new ArrayList<CapabilityRes>();
        for (McpCapabilityEntity entity : capabilityMapper.selectPublishedByRoleCodes(roleCodes)) {
            resList.add(CapabilityRes.fromEntity(entity));
        }
        return resList;
    }

    /**
     * 校验 Token 归属：不属于该用户时抛 403。
     *
     * @param id     Token ID
     * @param userId 期望的归属用户ID
     */
    @Override
    public void requireOwner(Long id, Long userId) {
        McpUserTokenEntity token = requireToken(id);
        if (userId == null || !userId.equals(token.getUserId())) {
            throw new BusinessException(CommonErrorCode.FORBIDDEN.getCode(), "只能操作自己的 Token");
        }
    }

    /**
     * 清理某用户下的全部 Token 及其能力勾选（删除用户时调用）。
     *
     * @param userId 用户ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTokensByUser(Long userId) {
        // 1、一次性按用户清理能力勾选（子查询按 user_id 关联 Token）。
        tokenCapabilityMapper.deleteByUserId(userId);

        // 2、再删该用户的全部 Token。
        userTokenMapper.deleteByUserId(userId);
    }

    /**
     * 校验勾选的能力必须落在该用户角色能力上限之内。
     *
     * @param userId       用户ID
     * @param capabilities 勾选的能力
     */
    private void checkWithinRoleLimit(Long userId, List<CapabilityRef> capabilities) {
        if (capabilities.isEmpty()) {
            return;
        }

        // 1、算出候选能力集合（角色上限）。
        Set<String> candidateKeys = new HashSet<String>();
        for (CapabilityRes candidate : candidateCapabilities(userId)) {
            candidateKeys.add(candidate.getCapabilityType() + ":" + candidate.getCapabilityCode());
        }

        // 2、逐个校验，超出上限的直接拒绝。
        for (CapabilityRef capability : capabilities) {
            String key = capability.getCapabilityType() + ":" + capability.getCapabilityCode();
            if (!candidateKeys.contains(key)) {
                throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(),
                        "能力超出该用户角色上限：" + capability.getCapabilityType() + "/" + capability.getCapabilityCode());
            }
        }
    }

    /**
     * 按主键查询 Token，不存在时抛 404。
     *
     * @param id Token ID
     * @return Token 实体
     */
    private McpUserTokenEntity requireToken(Long id) {
        McpUserTokenEntity token = userTokenMapper.selectById(id);
        if (token == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }
        return token;
    }

    /**
     * 把 Token 实体转换成响应（不含能力勾选，能力由调用方批量补齐）。
     *
     * @param entity Token 实体
     * @return Token 响应
     */
    private TokenRes convertToRes(McpUserTokenEntity entity) {
        TokenRes res = new TokenRes();
        res.setId(entity.getId());
        res.setUserId(entity.getUserId());
        res.setTokenName(entity.getTokenName());
        res.setTokenPrefix(entity.getTokenPrefix());
        res.setExpireTime(entity.getExpireTime());
        res.setIsActive(entity.getIsActive());
        res.setCreateTime(entity.getCreateTime());
        return res;
    }
}

package com.zjj.mcp.rbac.service.impl;

import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.entity.McpUserEntity;
import com.zjj.mcp.rbac.entity.McpUserRoleEntity;
import com.zjj.mcp.rbac.mapper.McpUserMapper;
import com.zjj.mcp.rbac.mapper.McpUserRoleMapper;
import com.zjj.mcp.rbac.pojo.dto.ResetPasswordReq;
import com.zjj.mcp.rbac.pojo.dto.UserCreateReq;
import com.zjj.mcp.rbac.pojo.dto.UserUpdateReq;
import com.zjj.mcp.rbac.pojo.vo.UserRes;
import com.zjj.mcp.rbac.service.UserService;
import com.zjj.mcp.security.LoginUserContext;
import com.zjj.mcp.token.service.TokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台用户管理业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class UserServiceImpl implements UserService {

    /** 每页最多允许查询的条数，防止一次拉全表 */
    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private McpUserMapper userMapper;

    @Autowired
    private McpUserRoleMapper userRoleMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenService tokenService;

    /**
     * 分页查询用户。
     *
     * @param keyword 用户名或显示名的模糊匹配关键字，可为空
     * @param page    页码，从 1 开始
     * @param size    每页条数
     * @return 分页结果
     */
    @Override
    public PageResult<UserRes> pageUsers(String keyword, int page, int size) {
        // 1、校验并纠正分页参数。
        int safePage = page < 1 ? 1 : page;
        int safeSize = size < 1 ? 10 : Math.min(size, MAX_PAGE_SIZE);

        // 2、查总数与当前页数据。
        String safeKeyword = keyword == null || keyword.trim().isEmpty() ? null : keyword.trim();
        long total = userMapper.countByKeyword(safeKeyword);
        List<McpUserEntity> entityList = userMapper.selectPage(safeKeyword, (safePage - 1) * safeSize, safeSize);
        if (entityList.isEmpty()) {
            return new PageResult<UserRes>(total, new ArrayList<UserRes>());
        }

        // 3、一次性查出本页用户的角色，避免逐个用户查询（N+1）。
        List<Long> userIds = new ArrayList<Long>();
        for (McpUserEntity entity : entityList) {
            userIds.add(entity.getId());
        }
        Map<Long, List<String>> roleMap = new HashMap<Long, List<String>>();
        for (McpUserRoleEntity relation : userRoleMapper.selectRoleCodesByUserIds(userIds)) {
            roleMap.computeIfAbsent(relation.getUserId(), key -> new ArrayList<String>()).add(relation.getRoleCode());
        }

        // 4、把实体转换成响应并补齐角色。
        List<UserRes> resList = new ArrayList<UserRes>();
        for (McpUserEntity entity : entityList) {
            UserRes res = convertToUserRes(entity);
            List<String> roleCodes = roleMap.get(entity.getId());
            res.setRoleCodes(roleCodes == null ? new ArrayList<String>() : roleCodes);
            resList.add(res);
        }
        return new PageResult<UserRes>(total, resList);
    }

    /**
     * 查询用户详情。
     *
     * @param id 用户ID
     * @return 用户详情
     */
    @Override
    public UserRes getUser(Long id) {
        McpUserEntity user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }
        UserRes res = convertToUserRes(user);
        res.setRoleCodes(userRoleMapper.selectRoleCodesByUserId(id));
        return res;
    }

    /**
     * 新增用户。
     *
     * @param req 新增用户请求
     * @return 新增后的用户详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserRes createUser(UserCreateReq req) {
        // 1、校验用户名不能重复。
        String username = req.getUsername().trim();
        if (userMapper.selectByUsername(username) != null) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "用户名已存在");
        }

        // 2、保存用户，密码用 BCrypt 加密后入库。
        McpUserEntity entity = new McpUserEntity();
        entity.setUsername(username);
        entity.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        entity.setDisplayName(req.getDisplayName());
        entity.setIsEnabled(req.getIsEnabled() == null ? RbacConstant.FLAG_YES : req.getIsEnabled());
        userMapper.insert(entity);

        // 3、保存用户与角色的关联。
        replaceUserRoles(entity.getId(), req.getRoleCodes());

        // 4、返回新增后的详情。
        return getUser(entity.getId());
    }

    /**
     * 修改用户的显示名、启用状态与角色。
     *
     * @param id  用户ID
     * @param req 修改用户请求
     * @return 修改后的用户详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserRes updateUser(Long id, UserUpdateReq req) {
        // 1、确认用户存在。
        McpUserEntity user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }

        // 2、算出本次修改后的最终状态，用于校验不能把最后一个管理员禁用或摘掉 ADMIN 角色。
        Integer effectiveEnabled = req.getIsEnabled() == null ? user.getIsEnabled() : req.getIsEnabled();
        List<String> effectiveRoleCodes = req.getRoleCodes() == null
                ? userRoleMapper.selectRoleCodesByUserId(id) : req.getRoleCodes();
        checkLastEnabledAdmin(user, effectiveEnabled, effectiveRoleCodes);

        // 3、更新显示名与启用状态（用户名、密码不在此接口修改）。
        McpUserEntity update = new McpUserEntity();
        update.setId(id);
        update.setDisplayName(req.getDisplayName());
        update.setIsEnabled(effectiveEnabled);
        userMapper.update(update);

        // 4、整体替换用户角色。
        replaceUserRoles(id, req.getRoleCodes());

        // 5、返回最新详情。
        return getUser(id);
    }

    /**
     * 删除用户。
     *
     * @param id 用户ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteUser(Long id) {
        // 1、确认用户存在。
        McpUserEntity user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }

        // 2、不允许删除当前登录的自己。
        if (id.equals(LoginUserContext.currentUserId())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "不能删除当前登录的账号");
        }

        // 3、不允许删掉最后一个启用的管理员。
        checkLastEnabledAdmin(user, RbacConstant.FLAG_NO, new ArrayList<String>());

        // 4、先清理该用户的 MCP Token 与角色关联，再删用户。
        tokenService.deleteTokensByUser(id);
        userRoleMapper.deleteByUserId(id);
        userMapper.deleteById(id);
    }

    /**
     * 重置用户密码。
     *
     * @param id  用户ID
     * @param req 重置密码请求
     */
    @Override
    public void resetPassword(Long id, ResetPasswordReq req) {
        // 1、确认用户存在。
        if (userMapper.selectById(id) == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }

        // 2、加密后写回新密码。
        userMapper.updatePassword(id, passwordEncoder.encode(req.getNewPassword()));
    }

    /**
     * 整体替换用户与角色的关联（先删后插）。
     *
     * @param userId    用户ID
     * @param roleCodes 角色编码列表，可为空表示不分配角色
     */
    private void replaceUserRoles(Long userId, List<String> roleCodes) {
        userRoleMapper.deleteByUserId(userId);
        if (roleCodes == null) {
            return;
        }
        for (String roleCode : roleCodes) {
            if (roleCode != null && !roleCode.trim().isEmpty()) {
                userRoleMapper.insert(userId, roleCode.trim());
            }
        }
    }

    /**
     * 校验本次修改不会让系统失去最后一个启用的管理员。
     *
     * @param user          修改前的用户
     * @param newIsEnabled  修改后的启用状态
     * @param newRoleCodes  修改后的角色编码列表
     */
    private void checkLastEnabledAdmin(McpUserEntity user, Integer newIsEnabled, List<String> newRoleCodes) {
        // 1、只有"当前是启用状态的管理员"才需要校验。
        boolean isCurrentEnabledAdmin = RbacConstant.FLAG_YES.equals(user.getIsEnabled())
                && userRoleMapper.selectRoleCodesByUserId(user.getId()).contains(RbacConstant.ADMIN_ROLE_CODE);
        if (!isCurrentEnabledAdmin) {
            return;
        }

        // 2、修改后仍然是"启用状态的管理员"就放行。
        boolean willKeepEnabledAdmin = RbacConstant.FLAG_YES.equals(newIsEnabled)
                && newRoleCodes.contains(RbacConstant.ADMIN_ROLE_CODE);
        if (willKeepEnabledAdmin) {
            return;
        }

        // 3、否则加锁重查启用管理员，确认还有别的：加锁让并发改动串行化，避免同时放行导致零管理员。
        long otherEnabledAdminCount = 0;
        for (Long adminId : userMapper.selectEnabledAdminIdsForUpdate()) {
            if (!adminId.equals(user.getId())) {
                otherEnabledAdminCount++;
            }
        }
        if (otherEnabledAdminCount == 0) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "系统必须保留至少一个启用状态的管理员账号");
        }
    }

    /**
     * 把用户实体转换成用户响应，并补齐角色编码。
     *
     * @param entity 用户实体
     * @return 用户响应
     */
    private UserRes convertToUserRes(McpUserEntity entity) {
        UserRes res = new UserRes();
        res.setId(entity.getId());
        res.setUsername(entity.getUsername());
        res.setDisplayName(entity.getDisplayName());
        res.setIsEnabled(entity.getIsEnabled());
        res.setCreateTime(entity.getCreateTime());
        return res;
    }
}

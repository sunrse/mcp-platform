package com.zjj.mcp.datasource.service.impl;

import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.datasource.entity.McpDataSourceEntity;
import com.zjj.mcp.datasource.mapper.McpDataSourceMapper;
import com.zjj.mcp.datasource.pojo.dto.DataSourceSaveReq;
import com.zjj.mcp.datasource.pojo.vo.DataSourceRes;
import com.zjj.mcp.datasource.service.DataSourceService;
import com.zjj.mcp.datasource.support.DataSourceConnectionTester;
import com.zjj.mcp.datasource.support.DataSourcePasswordCodec;
import com.zjj.mcp.datasource.support.ExternalDataSourcePoolManager;
import com.zjj.mcp.security.LoginUserContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;

/**
 * 外部只读数据源管理业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class DataSourceServiceImpl implements DataSourceService {

    /** 每页最多允许查询的条数，防止一次拉全表 */
    private static final int MAX_PAGE_SIZE = 100;

    private static final String DB_TYPE_MYSQL = "MYSQL";

    private static final String LIFECYCLE_DRAFT = "DRAFT";
    private static final String LIFECYCLE_PUBLISHED = "PUBLISHED";
    private static final String LIFECYCLE_OFFLINE = "OFFLINE";

    @Autowired
    private McpDataSourceMapper dataSourceMapper;

    @Autowired
    private DataSourcePasswordCodec passwordCodec;

    @Autowired
    private DataSourceConnectionTester connectionTester;

    @Autowired
    private ExternalDataSourcePoolManager poolManager;

    /**
     * 分页查询数据源。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为空
     * @param lifecycle 生命周期，可为空
     * @param page      页码，从 1 开始
     * @param size      每页条数
     * @return 数据源分页结果
     */
    @Override
    public PageResult<DataSourceRes> pageDataSources(String keyword, String lifecycle, int page, int size) {
        // 1、校验并纠正分页参数。
        int safePage = page < 1 ? 1 : page;
        int safeSize = size < 1 ? 10 : Math.min(size, MAX_PAGE_SIZE);

        // 2、整理查询条件。
        String safeKeyword = isEmpty(keyword) ? null : keyword.trim();
        String safeLifecycle = isEmpty(lifecycle) ? null : lifecycle.trim();

        // 3、查总数与当前页数据。
        long total = dataSourceMapper.countPage(safeKeyword, safeLifecycle);
        List<McpDataSourceEntity> entityList = dataSourceMapper.selectPage(safeKeyword, safeLifecycle,
                (safePage - 1) * safeSize, safeSize);

        // 4、转换成响应。
        List<DataSourceRes> resList = new ArrayList<DataSourceRes>();
        for (McpDataSourceEntity entity : entityList) {
            resList.add(DataSourceRes.fromEntity(entity));
        }
        return new PageResult<DataSourceRes>(total, resList);
    }

    /**
     * 查询数据源详情。
     *
     * @param id 数据源ID
     * @return 数据源详情
     */
    @Override
    public DataSourceRes getDataSource(Long id) {
        return DataSourceRes.fromEntity(requireDataSource(id));
    }

    /**
     * 新增数据源，初始为草稿状态。
     *
     * @param req 数据源保存请求
     * @return 新增后的数据源详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public DataSourceRes createDataSource(DataSourceSaveReq req) {
        // 1、校验数据源编码不能重复。
        String datasourceKey = req.getDatasourceKey().trim();
        if (dataSourceMapper.selectByKey(datasourceKey) != null) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "数据源编码已存在：" + datasourceKey);
        }

        // 2、校验库类型，密码加密后落库。
        validateDbType(req.getDbType());
        McpDataSourceEntity entity = new McpDataSourceEntity();
        entity.setDatasourceKey(datasourceKey);
        entity.setName(req.getName().trim());
        entity.setDbType(DB_TYPE_MYSQL);
        entity.setJdbcUrl(req.getJdbcUrl().trim());
        entity.setUsername(req.getUsername().trim());
        entity.setPasswordEncrypted(passwordCodec.encrypt(req.getPassword()));
        entity.setExtraJdbcProps(emptyToNull(req.getExtraJdbcProps()));
        entity.setDescription(req.getDescription());
        entity.setLifecycle(LIFECYCLE_DRAFT);
        entity.setLastOperatorId(LoginUserContext.currentUserId());

        // 3、保存并返回详情。
        dataSourceMapper.insert(entity);
        return getDataSource(entity.getId());
    }

    /**
     * 修改数据源，只有草稿或已下线状态可以修改。
     *
     * @param id  数据源ID
     * @param req 数据源保存请求
     * @return 修改后的数据源详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public DataSourceRes updateDataSource(Long id, DataSourceSaveReq req) {
        // 1、确认数据源存在且处于可编辑状态。
        McpDataSourceEntity oldEntity = requireDataSource(id);
        if (!isEditable(oldEntity.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只有草稿或已下线状态的数据源可以编辑");
        }

        // 2、校验库类型；密码留空表示沿用原密码。
        validateDbType(req.getDbType());
        McpDataSourceEntity update = new McpDataSourceEntity();
        update.setId(id);
        update.setName(req.getName().trim());
        update.setDbType(DB_TYPE_MYSQL);
        update.setJdbcUrl(req.getJdbcUrl().trim());
        update.setUsername(req.getUsername().trim());
        update.setPasswordEncrypted(resolvePassword(req.getPassword(), oldEntity));
        update.setExtraJdbcProps(emptyToNull(req.getExtraJdbcProps()));
        update.setDescription(req.getDescription());
        update.setLastOperatorId(LoginUserContext.currentUserId());

        // 3、更新配置，并清掉旧连接池（含其它实例）让下次查询按新配置重建。
        // 清池与广播必须等事务提交后：否则其它实例收到广播清池后，可能读到未提交的旧配置重建出旧池，
        // 且提交后不会再有第二次广播，B 实例就一直用旧池。
        dataSourceMapper.update(update);
        String datasourceKey = oldEntity.getDatasourceKey();
        afterCommit(() -> poolManager.evictPoolAndBroadcast(datasourceKey));
        return getDataSource(id);
    }

    /**
     * 发布数据源（草稿/已下线 → 已发布），发布前做一次连通性与只读校验。
     *
     * @param id 数据源ID
     */
    @Override
    public void publishDataSource(Long id) {
        // 1、确认数据源存在且未处于发布状态。
        McpDataSourceEntity datasource = requireDataSource(id);
        if (LIFECYCLE_PUBLISHED.equals(datasource.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "数据源已处于发布状态");
        }

        // 2、发布前必须能连上且是只读账号，否则拒绝发布。
        connectionTester.testReadonlyConnection(datasource.getJdbcUrl(), datasource.getUsername(),
                passwordCodec.decrypt(datasource.getPasswordEncrypted()), datasource.getExtraJdbcProps());

        // 3、更新生命周期。
        dataSourceMapper.updateLifecycle(id, LIFECYCLE_PUBLISHED);
    }

    /**
     * 下线数据源（已发布 → 已下线）。
     *
     * @param id 数据源ID
     */
    @Override
    public void offlineDataSource(Long id) {
        // 1、确认数据源存在且处于已发布状态。
        McpDataSourceEntity datasource = requireDataSource(id);
        if (!LIFECYCLE_PUBLISHED.equals(datasource.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只有已发布的数据源可以下线");
        }

        // 2、更新生命周期，并清掉连接池。
        dataSourceMapper.updateLifecycle(id, LIFECYCLE_OFFLINE);
        poolManager.evictPoolAndBroadcast(datasource.getDatasourceKey());
    }

    /**
     * 删除数据源，只有草稿或已下线状态可以删除。
     *
     * @param id 数据源ID
     */
    @Override
    public void deleteDataSource(Long id) {
        // 1、确认数据源存在。
        McpDataSourceEntity datasource = requireDataSource(id);

        // 2、已发布的必须先下线。
        if (LIFECYCLE_PUBLISHED.equals(datasource.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "已发布的数据源请先下线再删除");
        }

        // 3、删除并清掉连接池。
        dataSourceMapper.deleteById(id);
        poolManager.evictPoolAndBroadcast(datasource.getDatasourceKey());
    }

    /**
     * 用请求里的连接信息做连通性与只读校验（保存前的表单测试）。
     *
     * @param req 数据源保存请求
     */
    @Override
    public void testConnection(DataSourceSaveReq req) {
        connectionTester.testReadonlyConnection(req.getJdbcUrl(), req.getUsername(), req.getPassword(),
                req.getExtraJdbcProps());
    }

    /**
     * 用已保存的连接信息做连通性与只读校验。
     *
     * @param id 数据源ID
     */
    @Override
    public void testConnection(Long id) {
        McpDataSourceEntity datasource = requireDataSource(id);
        connectionTester.testReadonlyConnection(datasource.getJdbcUrl(), datasource.getUsername(),
                passwordCodec.decrypt(datasource.getPasswordEncrypted()), datasource.getExtraJdbcProps());
    }

    /**
     * 注册事务提交后的回调。
     *
     * <p>数据源连接池的清池与跨实例广播必须等事务提交后才能做，否则其它实例可能读到未提交的旧配置。</p>
     *
     * @param action 提交后要执行的动作
     */
    private void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    /**
     * 解析修改时的密码：留空沿用原密文，否则加密新密码。
     *
     * @param newPassword 新密码明文，可为空
     * @param oldEntity   原数据源实体
     * @return 最终密码密文
     */
    private String resolvePassword(String newPassword, McpDataSourceEntity oldEntity) {
        if (isEmpty(newPassword)) {
            return oldEntity.getPasswordEncrypted();
        }
        return passwordCodec.encrypt(newPassword);
    }

    /**
     * 校验数据库类型，目前只支持 MYSQL。
     *
     * @param dbType 数据库类型，可为空
     */
    private void validateDbType(String dbType) {
        if (!isEmpty(dbType) && !DB_TYPE_MYSQL.equals(dbType.trim().toUpperCase())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "暂不支持的数据库类型：" + dbType);
        }
    }

    /**
     * 按主键查询数据源，不存在时抛 404。
     *
     * @param id 数据源ID
     * @return 数据源实体
     */
    private McpDataSourceEntity requireDataSource(Long id) {
        McpDataSourceEntity datasource = dataSourceMapper.selectById(id);
        if (datasource == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }
        return datasource;
    }

    /**
     * 判断数据源是否处于可编辑状态（草稿或已下线）。
     *
     * @param lifecycle 生命周期
     * @return true 表示可编辑
     */
    private boolean isEditable(String lifecycle) {
        return LIFECYCLE_DRAFT.equals(lifecycle) || LIFECYCLE_OFFLINE.equals(lifecycle);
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

    /**
     * 空字符串转 null。
     *
     * @param value 字符串
     * @return 处理后字符串
     */
    private String emptyToNull(String value) {
        return isEmpty(value) ? null : value.trim();
    }
}

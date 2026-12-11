package com.zjj.mcp.datasource.support;

import com.zjj.mcp.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link ExternalDataSourceSqlExecutor} 只读校验单元测试。
 *
 * <p>这是安全底线：任何写操作、多语句、导出文件或加锁读都必须被拒。</p>
 *
 * @author zhoucx 2026/12/05
 */
class ExternalDataSourceSqlExecutorTest {

    private final ExternalDataSourceSqlExecutor executor = new ExternalDataSourceSqlExecutor();

    /**
     * 单条带占位符的 SELECT 必须放行。
     */
    @Test
    void acceptPlainSelect() {
        assertDoesNotThrow(() -> executor.validateReadonlySql("select * from orders where user_id = ?"));
    }

    /**
     * 写语句必须被拒。
     */
    @Test
    void rejectWriteStatement() {
        assertThrows(BusinessException.class, () -> executor.validateReadonlySql("delete from orders"));
        assertThrows(BusinessException.class, () -> executor.validateReadonlySql("update orders set status = 1"));
        assertThrows(BusinessException.class, () -> executor.validateReadonlySql("drop table orders"));
    }

    /**
     * 多条语句必须被拒（防止 SQL 注入式的语句拼接）。
     */
    @Test
    void rejectMultipleStatements() {
        assertThrows(BusinessException.class, () -> executor.validateReadonlySql("select 1; select 2"));
    }

    /**
     * 导出文件与加锁读不属于只读查询，必须被拒。
     */
    @Test
    void rejectOutfileAndForUpdate() {
        assertThrows(BusinessException.class,
                () -> executor.validateReadonlySql("select * from orders into outfile '/tmp/x'"));
        assertThrows(BusinessException.class,
                () -> executor.validateReadonlySql("select * from orders for update"));
    }

    /**
     * 空 SQL 必须被拒。
     */
    @Test
    void rejectBlankSql() {
        assertThrows(BusinessException.class, () -> executor.validateReadonlySql("   "));
    }
}

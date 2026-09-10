package com.servicecloud.infra.tenant;

import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.servicecloud.common.context.TenantContext;
import net.sf.jsqlparser.statement.delete.Delete;
import net.sf.jsqlparser.statement.insert.Insert;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.update.Update;

/**
 * 平台视角租户条件跳过
 * <p>
 * 背景: mybatis-plus 3.5.7 的 TenantLineInnerInterceptor 对 getTenantId() 返回 null
 * 没有跳过处理, 会拼出 "tenant_id = null" 导致平台管理员(无租户上下文)查不到任何数据。
 * 3.5.9+ 拆分 jsqlparser 模块后提供了 NullValue 支持, 升级后此类可移除。
 * 此处通过子类化在平台视角(tenantId == null)下整体跳过租户 SQL 注入。
 */
public class TenantLineSkipInterceptor extends TenantLineInnerInterceptor {

    public TenantLineSkipInterceptor(TenantLineHandler handler) {
        super(handler);
    }

    @Override
    protected void processSelect(Select select, int index, String sql, Object obj) {
        if (TenantContext.tenantId() == null) {
            return;
        }
        super.processSelect(select, index, sql, obj);
    }

    @Override
    protected void processInsert(Insert insert, int index, String sql, Object obj) {
        if (TenantContext.tenantId() == null) {
            return;
        }
        super.processInsert(insert, index, sql, obj);
    }

    @Override
    protected void processUpdate(Update update, int index, String sql, Object obj) {
        if (TenantContext.tenantId() == null) {
            return;
        }
        super.processUpdate(update, index, sql, obj);
    }

    @Override
    protected void processDelete(Delete delete, int index, String sql, Object obj) {
        if (TenantContext.tenantId() == null) {
            return;
        }
        super.processDelete(delete, index, sql, obj);
    }
}

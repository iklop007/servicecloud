package com.servicecloud.infra.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.servicecloud.common.context.TenantContext;
import com.servicecloud.common.id.SnowflakeIdGenerator;
import com.servicecloud.infra.tenant.TenantLineSkipInterceptor;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 配置: 分页 + 多租户 SQL 拦截 + 字段自动填充 + 雪花 ID
 * <p>
 * 多租户实现说明: TenantLineInnerInterceptor 在 SQL 解析阶段自动追加 tenant_id 条件,
 * 业务代码无需手写租户过滤, 从根本上避免漏加条件导致的租户数据串号。
 * 平台管理员(TenantContext 为空)不加过滤, 即全量视角。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        // 平台视角跳过租户注入的逻辑见 TenantLineSkipInterceptor(3.5.7 null 处理缺陷的 workaround)
        interceptor.addInnerInterceptor(new TenantLineSkipInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                Long tenantId = TenantContext.tenantId();
                return tenantId == null ? null : new LongValue(tenantId);
            }

            @Override
            public String getTenantIdColumn() {
                return "tenant_id";
            }

            @Override
            public boolean ignoreTable(String tableName) {
                // 平台级表: 租户表本身 / 选举锁表, 不走租户过滤
                return "sys_leader_lock".equalsIgnoreCase(tableName)
                        || "sys_tenant".equalsIgnoreCase(tableName);
            }
        }));
        return interceptor;
    }

    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new MetaObjectHandler() {
            @Override
            public void insertFill(MetaObject metaObject) {
                LocalDateTime now = LocalDateTime.now();
                strictInsertFill(metaObject, "createdAt", LocalDateTime.class, now);
                strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, now);
            }

            @Override
            public void updateFill(MetaObject metaObject) {
                strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
            }
        };
    }

    @Bean
    public IdentifierGenerator identifierGenerator(InfraProperties props) {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(props.getWorkerId());
        return entity -> generator.nextId();
    }
}

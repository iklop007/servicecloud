package com.servicecloud.ticket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.servicecloud.ticket.entity.Ticket;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public interface TicketMapper extends BaseMapper<Ticket> {

    /**
     * 工单检索(动态条件), SQL 见 mapper/TicketMapper.xml
     * 注意: 租户条件由多租户拦截器统一注入, 此处不写 tenant_id
     */
    List<Ticket> search(@Param("keyword") String keyword,
                        @Param("status") String status,
                        @Param("priority") Integer priority,
                        @Param("categoryId") Long categoryId,
                        @Param("assigneeId") Long assigneeId,
                        @Param("creatorId") Long creatorId,
                        @Param("offset") long offset,
                        @Param("size") long size);

    long countSearch(@Param("keyword") String keyword,
                     @Param("status") String status,
                     @Param("priority") Integer priority,
                     @Param("categoryId") Long categoryId,
                     @Param("assigneeId") Long assigneeId,
                     @Param("creatorId") Long creatorId);

    List<Map<String, Object>> countByStatus();

    List<Map<String, Object>> trendByDay(@Param("days") int days);

    /** SLA 巡检: 未超时且已过时限的活跃工单 */
    @Select("""
            SELECT * FROM ticket
            WHERE deleted = 0 AND sla_breached = 0
              AND status IN ('PENDING', 'APPROVING', 'PROCESSING')
              AND (respond_due_at < #{now} OR resolve_due_at < #{now})
            LIMIT 200
            """)
    List<Ticket> selectSlaDue(@Param("now") LocalDateTime now);

    long countActive();
}

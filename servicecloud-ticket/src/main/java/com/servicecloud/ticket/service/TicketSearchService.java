package com.servicecloud.ticket.service;

import com.servicecloud.common.core.PageResult;
import com.servicecloud.ticket.dto.TicketQuery;
import com.servicecloud.ticket.entity.Ticket;
import com.servicecloud.ticket.vo.TicketVO;

/**
 * 工单检索抽象
 * 实现: mysql(本地默认, LIKE 检索) / es(生产, 倒排索引, 见 {@link EsTicketSearchService})
 */
public interface TicketSearchService {

    PageResult<TicketVO> search(TicketQuery query);

    /** 索引维护, MySQL 实现为空操作 */
    void index(Ticket ticket);

    void remove(Long ticketId);
}

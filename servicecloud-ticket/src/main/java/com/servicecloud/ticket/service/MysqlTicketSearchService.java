package com.servicecloud.ticket.service;

import com.servicecloud.common.core.PageResult;
import com.servicecloud.ticket.dto.TicketQuery;
import com.servicecloud.ticket.entity.Ticket;
import com.servicecloud.ticket.mapper.TicketMapper;
import com.servicecloud.ticket.vo.TicketVO;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * MySQL 检索实现: 数据量低于千万级时 LIKE 检索可接受,
 * 工单量增长后切换 search.type=es 无缝升级(接口不变)
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "servicecloud.search.type", havingValue = "mysql", matchIfMissing = true)
public class MysqlTicketSearchService implements TicketSearchService {

    private final TicketMapper ticketMapper;

    @Override
    public PageResult<TicketVO> search(TicketQuery query) {
        long offset = (query.getPage() - 1) * query.getSize();
        List<Ticket> tickets = ticketMapper.search(
                query.getKeyword(), query.getStatus(), query.getPriority(),
                query.getCategoryId(), query.getAssigneeId(), query.getCreatorId(),
                offset, query.getSize());
        long total = ticketMapper.countSearch(
                query.getKeyword(), query.getStatus(), query.getPriority(),
                query.getCategoryId(), query.getAssigneeId(), query.getCreatorId());

        PageResult<TicketVO> result = new PageResult<>();
        result.setPage(query.getPage());
        result.setSize(query.getSize());
        result.setTotal(total);
        result.setRecords(tickets.stream().map(TicketConverter::toVO).toList());
        return result;
    }

    @Override
    public void index(Ticket ticket) {
        // MySQL 实现无需索引维护
    }

    @Override
    public void remove(Long ticketId) {
        // MySQL 实现无需索引维护
    }
}

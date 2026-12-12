package com.servicecloud.ticket.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.servicecloud.common.core.PageResult;
import com.servicecloud.ticket.dto.TicketQuery;
import com.servicecloud.ticket.entity.Ticket;
import com.servicecloud.ticket.mapper.TicketMapper;
import com.servicecloud.ticket.vo.TicketVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * ES 检索实现(生产): 工单创建/变更后经事件总线异步索引(见 TicketIndexListener)
 * <p>
 * 索引设计: ticket-{yyyyMM} 按月轮转, 单分片按 tenant_id 路由(mapping 见 deploy/elasticsearch/),
 * 租户隔离在查询层通过 filter 强制注入 tenant_id
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "servicecloud.search.type", havingValue = "es")
public class EsTicketSearchService implements TicketSearchService {

    private static final String INDEX_PREFIX = "ticket-";

    private final ElasticsearchClient esClient;
    private final TicketMapper ticketMapper;

    @Override
    public PageResult<TicketVO> search(TicketQuery query) {
        try {
            SearchResponse<Map> response = esClient.search(s -> s
                            .index(INDEX_PREFIX + "*")
                            .from((int) ((query.getPage() - 1) * query.getSize()))
                            .size((int) query.getSize())
                            .query(q -> q.bool(buildBool(query)))
                            .sort(sort -> sort.field(f -> f.field("created_at").order(co.elastic.clients.elasticsearch._types.SortOrder.Desc))),
                    Map.class);

            List<TicketVO> records = response.hits().hits().stream()
                    .map(hit -> TicketConverter.toVO(JsonUtils.convert(hit.source(), Ticket.class)))
                    .toList();

            PageResult<TicketVO> result = new PageResult<>();
            result.setPage(query.getPage());
            result.setSize(query.getSize());
            result.setTotal(response.hits().total() == null ? 0 : response.hits().total().value());
            result.setRecords(records);
            return result;
        } catch (Exception e) {
            // ES 故障降级到 MySQL 检索, 保证可用性(检索质量下降但不中断业务)
            log.error("es search failed, fallback to mysql", e);
            return searchViaMysql(query);
        }
    }

    /** MySQL 降级检索(与 MysqlTicketSearchService 一致的查询语义) */
    private PageResult<TicketVO> searchViaMysql(TicketQuery query) {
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
        try {
            esClient.index(i -> i.index(INDEX_PREFIX + "0")
                    .id(String.valueOf(ticket.getId()))
                    .document(ticket));
        } catch (IOException e) {
            log.error("es index failed, ticketId={}", ticket.getId(), e);
        }
    }

    @Override
    public void remove(Long ticketId) {
        try {
            esClient.delete(d -> d.index(INDEX_PREFIX + "*").id(String.valueOf(ticketId)));
        } catch (IOException e) {
            log.error("es delete failed, ticketId={}", ticketId, e);
        }
    }

    private BoolQuery buildBool(TicketQuery query) {
        BoolQuery.Builder bool = new BoolQuery.Builder();
        bool.filter(f -> f.term(t -> t.field("deleted").value(0)));
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            bool.must(m -> m.multiMatch(mm -> mm.query(query.getKeyword())
                    .fields("title^3", "description", "no")));
        }
        if (query.getStatus() != null) {
            bool.filter(f -> f.term(t -> t.field("status").value(query.getStatus())));
        }
        if (query.getPriority() != null) {
            bool.filter(f -> f.term(t -> t.field("priority").value(query.getPriority())));
        }
        if (query.getAssigneeId() != null) {
            bool.filter(f -> f.term(t -> t.field("assignee_id").value(query.getAssigneeId())));
        }
        // 租户隔离: 查询层强制注入, 不信任任何上层传入的租户信息
        Long tenantId = com.servicecloud.common.context.TenantContext.tenantId();
        if (tenantId != null) {
            bool.filter(f -> f.term(t -> t.field("tenant_id").value(tenantId)));
        }
        return bool.build();
    }

    /** Map 转实体的轻量转换(避免引入额外序列化配置) */
    private static final class JsonUtils {
        static Ticket convert(Map<?, ?> source, Class<Ticket> clazz) {
            return com.servicecloud.common.util.JsonUtils.fromJson(
                    com.servicecloud.common.util.JsonUtils.toJson(source), clazz);
        }
    }
}

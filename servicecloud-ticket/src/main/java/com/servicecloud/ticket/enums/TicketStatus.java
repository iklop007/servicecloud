package com.servicecloud.ticket.enums;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * 工单状态机: 状态与合法流转矩阵
 * <pre>
 * PENDING(待接单) ──assign──▶ PROCESSING(处理中) ──resolve──▶ RESOLVED(已解决) ──close──▶ CLOSED(已关闭)
 *      │ submit(P0/P1审批)                                        │ reopen                     ▲
 *      ▼                                                          ▼                            │
 * APPROVING(审批中) ──approve──▶ PROCESSING ◀──────────── reopen ◀─────────────────────────────┘
 *      └── reject ──▶ PENDING
 * </pre>
 * 非法流转直接拒绝(TICKET_STATE_FORBIDDEN), 从模型层面杜绝脏状态
 */
public enum TicketStatus {

    PENDING, APPROVING, PROCESSING, RESOLVED, CLOSED;

    private static final Map<TicketStatus, Map<String, TicketStatus>> TRANSITIONS = new EnumMap<>(TicketStatus.class);

    static {
        TRANSITIONS.put(PENDING, Map.of(
                "ASSIGN", PROCESSING,
                "SUBMIT", APPROVING,
                "CANCEL", CLOSED));
        TRANSITIONS.put(APPROVING, Map.of(
                "APPROVE", PROCESSING,
                "REJECT", PENDING));
        TRANSITIONS.put(PROCESSING, Map.of(
                "RESOLVE", RESOLVED,
                "RETURN", PENDING,
                "CLOSE", CLOSED));
        TRANSITIONS.put(RESOLVED, Map.of(
                "CLOSE", CLOSED,
                "REOPEN", PROCESSING));
        TRANSITIONS.put(CLOSED, Map.of(
                "REOPEN", PROCESSING));
    }

    public TicketStatus next(String action) {
        Map<String, TicketStatus> actions = TRANSITIONS.get(this);
        return actions == null ? null : actions.get(action);
    }

    public static Set<String> actionsOf(TicketStatus status) {
        Map<String, TicketStatus> actions = TRANSITIONS.get(status);
        return actions == null ? Set.of() : actions.keySet();
    }
}

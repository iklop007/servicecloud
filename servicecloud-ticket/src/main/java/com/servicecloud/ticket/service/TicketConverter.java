package com.servicecloud.ticket.service;

import com.servicecloud.ticket.entity.Ticket;
import com.servicecloud.ticket.vo.TicketVO;

final class TicketConverter {

    private TicketConverter() {
    }

    static TicketVO toVO(Ticket t) {
        TicketVO vo = new TicketVO();
        vo.setId(t.getId());
        vo.setNo(t.getNo());
        vo.setTitle(t.getTitle());
        vo.setDescription(t.getDescription());
        vo.setCategoryId(t.getCategoryId());
        vo.setCategoryName(t.getCategoryName());
        vo.setPriority(t.getPriority());
        vo.setStatus(t.getStatus());
        vo.setSlaBreached(t.getSlaBreached());
        vo.setRespondDueAt(t.getRespondDueAt());
        vo.setResolveDueAt(t.getResolveDueAt());
        vo.setRespondedAt(t.getRespondedAt());
        vo.setResolvedAt(t.getResolvedAt());
        vo.setAssigneeId(t.getAssigneeId());
        vo.setAssigneeName(t.getAssigneeName());
        vo.setCreatorId(t.getCreatorId());
        vo.setCreatorName(t.getCreatorName());
        vo.setChannel(t.getChannel());
        vo.setCreatedAt(t.getCreatedAt());
        return vo;
    }
}

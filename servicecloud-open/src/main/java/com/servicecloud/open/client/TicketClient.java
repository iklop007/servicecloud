package com.servicecloud.open.client;

import com.servicecloud.common.core.PageResult;
import com.servicecloud.common.core.R;
import com.servicecloud.open.vo.OpenTicketVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 工单服务内部接口客户端: 开放 API 的工单查询代理到工单服务
 * 注意: 返回类型为 open 服务自己的 VO, 与 ticket 服务的 VO 结构对齐(JSON 契约)但类型解耦
 */
@FeignClient(name = "servicecloud-ticket", url = "${servicecloud.services.ticket.url:}", contextId = "ticket")
public interface TicketClient {

    @GetMapping("/internal/tickets")
    R<PageResult<OpenTicketVO>> page(@RequestParam("status") String status,
                                     @RequestParam("keyword") String keyword,
                                     @RequestParam("page") long page,
                                     @RequestParam("size") long size);
}

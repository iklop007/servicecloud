package com.servicecloud.ticket.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.servicecloud.infra.tenant.TenantCodeResolver;
import com.servicecloud.ticket.entity.Ticket;
import com.servicecloud.ticket.entity.TicketCategory;
import com.servicecloud.ticket.mapper.TicketCategoryMapper;
import com.servicecloud.ticket.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Random;

/**
 * 演示环境种子数据(幂等): 工单分类 + 演示租户近两周的工单样本
 * 数据分布贴近真实客服场景(高峰集中白天, P2 为主, 部分超时)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TicketDataInitializer implements ApplicationRunner {

    private static final String[] TITLES = {
            "无法登录企业邮箱, 提示密码错误", "打印机无法连接, 报错 0x0000011b", "VPN 连接后无法访问内网系统",
            "报销系统提交单据失败", "办公区 WiFi 信号不稳定", "新员工电脑需要安装开发环境",
            "财务软件导出报表乱码", "会议室投屏设备无法使用", "CRM 系统客户数据导出超时",
            "门禁卡刷不开研发区大门", "邮件附件超过大小限制发送失败", "SSO 单点登录跳转异常",
            "代码仓库 push 超时", "监控大屏显示离线", "发票系统开具发票卡顿", "官网访问偶尔 502",
            "桌面云虚拟机开机黑屏", "统一通讯录同步延迟", "数据备份任务失败告警", "客服系统工单无法指派"
    };

    private final TicketMapper ticketMapper;
    private final TicketCategoryMapper categoryMapper;
    private final TenantCodeResolver tenantCodeResolver;

    @Override
    public void run(ApplicationArguments args) {
        // 依赖 iam 服务先行启动完成租户初始化; 租户未就绪时跳过, 下次启动补种
        Long nebulaId = tenantCodeResolver.tenantIdByCode("nebula");
        Long yunqiId = tenantCodeResolver.tenantIdByCode("yunqi");
        if (nebulaId == null || yunqiId == null) {
            log.warn("demo tenants not ready, skip ticket seed (ensure iam started first)");
            return;
        }
        ensureCategories(nebulaId);
        ensureCategories(yunqiId);
        seedTickets(nebulaId);
    }

    private void ensureCategories(Long tenantId) {
        if (categoryMapper.selectCount(new LambdaQueryWrapper<TicketCategory>()
                .eq(TicketCategory::getTenantId, tenantId)) > 0) {
            return;
        }
        String[][] categories = {
                {"系统故障", "0"}, {"软件使用", "2"}, {"账号权限", "2"},
                {"设备报修", "3"}, {"网络问题", "2"}, {"其他", "3"}
        };
        int sort = 0;
        for (String[] c : categories) {
            TicketCategory category = new TicketCategory();
            category.setTenantId(tenantId);
            category.setName(c[0]);
            category.setDefaultPriority(Integer.parseInt(c[1]));
            category.setSort(sort++);
            categoryMapper.insert(category);
        }
    }

    private void seedTickets(Long tenantId) {
        String creator1Name = "王伟";
        String assignee1Name = "李娜";
        String assignee2Name = "陈杰";
        if (ticketMapper.selectCount(new LambdaQueryWrapper<Ticket>()
                .eq(Ticket::getTenantId, tenantId)) > 0) {
            return;
        }
        Random random = new Random(42);
        LocalDate today = LocalDate.now();
        int seq = 1;
        for (int day = 13; day >= 0; day--) {
            LocalDate date = today.minusDays(day);
            int count = 1 + random.nextInt(2);
            for (int i = 0; i < count; i++) {
                Ticket ticket = new Ticket();
                ticket.setTenantId(tenantId);
                ticket.setNo("T" + date.format(DateTimeFormatter.BASIC_ISO_DATE)
                        + "-" + String.format("%04d", seq++));
                String title = TITLES[random.nextInt(TITLES.length)];
                ticket.setTitle(title);
                ticket.setDescription("详情描述: " + title + ", 影响范围: 部门内 3-5 人, 期望尽快处理。");
                ticket.setCategoryName(new String[]{"系统故障", "软件使用", "账号权限", "设备报修", "网络问题", "其他"}[random.nextInt(6)]);
                int priority = random.nextInt(100) < 10 ? 0 : random.nextInt(100) < 30 ? 1 : random.nextInt(100) < 70 ? 2 : 3;
                ticket.setPriority(priority);
                LocalDateTime createdAt = date.atTime(9 + random.nextInt(9), random.nextInt(60));
                ticket.setCreatedAt(createdAt);
                ticket.setUpdatedAt(createdAt);
                // 老工单大部分已关闭, 近两天还有活跃单
                String status;
                if (day < 11) {
                    status = "CLOSED";
                } else if (day < 13) {
                    status = random.nextBoolean() ? "RESOLVED" : "CLOSED";
                } else {
                    status = new String[]{"PENDING", "PENDING", "PROCESSING", "PROCESSING"}[random.nextInt(4)];
                }
                ticket.setStatus(status);
                ticket.setCreatorId(1L);
                ticket.setCreatorName(random.nextBoolean() ? creator1Name : "张明");
                if (!"PENDING".equals(status) && !"CLOSED".equals(status)) {
                    ticket.setAssigneeId(2L);
                    ticket.setAssigneeName(random.nextBoolean() ? assignee1Name : assignee2Name);
                } else if ("CLOSED".equals(status)) {
                    ticket.setAssigneeId(2L);
                    ticket.setAssigneeName(random.nextBoolean() ? assignee1Name : assignee2Name);
                }
                ticket.setRespondedAt("PENDING".equals(status) ? null : createdAt.plusMinutes(10 + random.nextInt(50)));
                ticket.setResolvedAt("RESOLVED".equals(status) || "CLOSED".equals(status)
                        ? createdAt.plusHours(1 + random.nextInt(30)) : null);
                // 少量单标记 SLA 违约, 演示巡检告警
                ticket.setSlaBreached(day < 3 && random.nextInt(10) == 0 ? 1 : 0);
                ticket.setRespondDueAt(createdAt.plusHours(2));
                ticket.setResolveDueAt(createdAt.plusHours(24));
                ticket.setChannel("WEB");
                ticketMapper.insert(ticket);
            }
        }
        log.info("ticket demo data initialized for tenant {}", tenantId);
    }
}

package com.servicecloud.agent.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.servicecloud.agent.entity.AgentKnowledge;
import com.servicecloud.agent.mapper.AgentKnowledgeMapper;
import com.servicecloud.infra.tenant.TenantCodeResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 演示环境种子数据(幂等): 演示租户知识库
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentDataInitializer implements ApplicationRunner {

    private final AgentKnowledgeMapper knowledgeMapper;
    private final TenantCodeResolver tenantCodeResolver;

    @Override
    public void run(ApplicationArguments args) {
        Long nebulaId = tenantCodeResolver.tenantIdByCode("nebula");
        if (nebulaId == null) {
            log.warn("demo tenant not ready, skip agent seed");
            return;
        }
        if (knowledgeMapper.selectCount(new LambdaQueryWrapper<AgentKnowledge>()
                .eq(AgentKnowledge::getTenantId, nebulaId)) > 0) {
            return;
        }
        seed(nebulaId, "账号权限", "VPN 连接不上怎么办",
                "1. 确认账号密码是否正确, 密码错误 5 次会临时锁定 15 分钟;\n2. 检查本机时间是否与服务器偏差超过 5 分钟;\n3. 卸载重装 VPN 客户端(下载地址见内网门户);\n4. 仍无法解决请提交工单, 附上错误截图。",
                "VPN,vpn,连不上,连接失败,无法访问内网");
        seed(nebulaId, "账号权限", "企业邮箱密码找回流程",
                "密码找回需通过直属主管在 OA 系统提交重置申请, IT 服务台 2 小时内处理;\n紧急情况(主管不在)可直接提交 P0 工单并电话联系值班工程师。",
                "邮箱,密码,找回,登录,无法登录");
        seed(nebulaId, "设备报修", "打印机常见故障处理",
                "报错 0x0000011b: 更新打印机驱动或安装系统补丁 KB5005652;\n卡纸: 按机身图示取出卡纸, 勿用力拉扯;\n脱机: 检查网线/无线连接, 重启打印服务。",
                "打印机,打印,卡纸,报错");
        seed(nebulaId, "软件使用", "报销系统常见问题",
                "单据无法提交: 检查必填字段与发票附件是否完整;\n导出乱码: 使用 Chrome 浏览器, 编码选择 UTF-8;\n审批看不到待办: 联系部门秘书确认审批流配置。",
                "报销,单据,提交失败,乱码");
        log.info("agent knowledge seeded for tenant {}", nebulaId);
    }

    private void seed(Long tenantId, String category, String title, String content, String keywords) {
        AgentKnowledge knowledge = new AgentKnowledge();
        knowledge.setTenantId(tenantId);
        knowledge.setCategory(category);
        knowledge.setTitle(title);
        knowledge.setContent(content);
        knowledge.setKeywords(keywords);
        knowledge.setStatus(1);
        knowledgeMapper.insert(knowledge);
    }
}

package com.servicecloud.agent.tool;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.servicecloud.agent.entity.AgentKnowledge;
import com.servicecloud.agent.mapper.AgentKnowledgeMapper;
import com.servicecloud.common.spi.Spi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 知识库检索工具(一期为关键词匹配, 二期向量化见 docs/04-ai-agent-roadmap.md)
 */
@Spi("knowledge_search")
@Component
@RequiredArgsConstructor
public class KnowledgeSearchTool implements AgentTool {

    private final AgentKnowledgeMapper knowledgeMapper;

    @Override
    public String name() {
        return "knowledge_search";
    }

    @Override
    public String description() {
        return "检索租户知识库, 返回与问题相关的知识条目";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of("query", Map.of("type", "string", "description", "检索问题")),
                "required", java.util.List.of("query"));
    }

    @Override
    public ToolResult execute(Map<String, Object> args, ToolContext context) {
        String query = String.valueOf(args.getOrDefault("query", ""));
        List<AgentKnowledge> all = knowledgeMapper.selectList(
                new LambdaQueryWrapper<AgentKnowledge>().eq(AgentKnowledge::getStatus, 1));
        // 关键词打分: 命中标题 3 分, 命中关键词 2 分, 命中内容 1 分
        List<AgentKnowledge> matched = new ArrayList<>();
        for (AgentKnowledge knowledge : all) {
            int score = 0;
            if (knowledge.getTitle() != null && knowledge.getTitle().contains(query)) {
                score += 3;
            }
            if (knowledge.getKeywords() != null && query.length() > 1) {
                for (String kw : knowledge.getKeywords().split(",")) {
                    if (query.contains(kw.trim()) || kw.trim().contains(query)) {
                        score += 2;
                    }
                }
            }
            if (knowledge.getContent() != null && knowledge.getContent().contains(query)) {
                score += 1;
            }
            if (score > 0) {
                matched.add(knowledge);
            }
        }
        if (matched.isEmpty()) {
            return ToolResult.ok("知识库中未找到相关内容, 建议联系服务台人工处理");
        }
        matched.sort((a, b) -> b.getTitle().length() - a.getTitle().length());
        StringBuilder sb = new StringBuilder("为您找到以下相关知识:\n");
        for (int i = 0; i < Math.min(3, matched.size()); i++) {
            AgentKnowledge knowledge = matched.get(i);
            sb.append("【").append(knowledge.getTitle()).append("】\n")
                    .append(knowledge.getContent()).append("\n\n");
        }
        return ToolResult.ok(sb.toString().trim());
    }
}

package com.anxin.agent.tool;

import com.anxin.common.utils.LogUtils;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 将所有 {@link AgentTool} Bean 挂到 {@link ToolRegistry}。
 */
@Component
public class AgentToolRegistrar {

    private final ToolRegistry toolRegistry;
    private final List<AgentTool> tools;

    /**
     * @param toolRegistry 工具注册表
     * @param tools        Spring 容器内所有 AgentTool Bean
     */
    public AgentToolRegistrar(ToolRegistry toolRegistry, List<AgentTool> tools) {
        this.toolRegistry = toolRegistry;
        this.tools = tools;
    }

    /**
     * 启动时将各 AgentTool Bean 注册到 ToolRegistry（含别名）。
     */
    @PostConstruct
    public void registerAll() {
        if (tools == null || tools.isEmpty()) {
            LogUtils.warn("[AgentToolRegistrar] 未发现任何 AgentTool Bean");
            return;
        }
        for (AgentTool tool : tools) {
            if (tool == null || tool.name() == null || tool.name().isBlank()) {
                continue;
            }
            toolRegistry.register(
                    tool.name(),
                    tool.description(),
                    tool.parametersJson(),
                    tool.dangerous(),
                    tool::execute);
            if (tool.aliases() != null) {
                for (String alias : tool.aliases()) {
                    if (alias != null && !alias.isBlank()) {
                        toolRegistry.registerAlias(alias.trim(), tool.name());
                    }
                }
            }
        }
        LogUtils.info("[AgentToolRegistrar] 已注册工具数={}", tools.size());
    }
}

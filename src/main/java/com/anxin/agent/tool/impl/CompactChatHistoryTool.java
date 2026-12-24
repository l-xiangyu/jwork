package com.anxin.agent.tool.impl;

import com.anxin.agent.engine.ContextCompressor;
import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * compact_chat_history：主动压缩当前对话历史。
 */
@Component
public class CompactChatHistoryTool implements AgentTool {

    private final ContextCompressor contextCompressor;

    /**
     * @param contextCompressor 共享压缩器
     */
    public CompactChatHistoryTool(ContextCompressor contextCompressor) {
        this.contextCompressor = contextCompressor;
    }

    @Override
    public String name() {
        return "compact_chat_history";
    }

    @Override
    public String description() {
        return "主动压缩当前对话历史";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{},"required":[]}
                """;
    }

    /**
     * 就地压缩 ctx.messages，保留最近 N 条非 system 消息。
     *
     * @return 压缩前后消息条数说明
     */
    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) {
        int before = ctx.getMessages() != null ? ctx.getMessages().size() : 0;
        contextCompressor.compress(ctx.getMessages(), Config.COMPRESS_KEEP_RECENT);
        int after = ctx.getMessages() != null ? ctx.getMessages().size() : 0;
        return "已压缩：消息 " + before + " → " + after;
    }
}

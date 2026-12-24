package com.anxin.agent.engine;

import com.anxin.agent.llm.ChatMessage;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 上下文压缩：与工具 compact_chat_history 共用（阈值读 Config）。
 */
@Component
public class ContextCompressor {

    /**
     * 超阈值则压缩；未超则原样返回。
     *
     * @return true 若发生了压缩
     */
    public boolean compressIfNeeded(List<ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return false;
        }
        int msgThreshold = Config.COMPRESS_MSG_THRESHOLD;
        int tokenThreshold = Config.COMPRESS_TOKEN_THRESHOLD;
        int keepRecent = Config.COMPRESS_KEEP_RECENT;
        int tokens = estimateTokens(messages);
        if (messages.size() < msgThreshold && tokens < tokenThreshold) {
            return false;
        }
        compress(messages, keepRecent);
        LogUtils.info("[compress] 触发压缩 msg={} tokens≈{} keep={}", messages.size(), tokens, keepRecent);
        return true;
    }

    /**
     * 强制压缩（工具调用或 CONTEXT_LENGTH 重试前）。
     *
     * @param messages   就地修改的消息列表
     * @param keepRecent 保留最近非 system 消息条数
     */
    public void compress(List<ChatMessage> messages, int keepRecent) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        int keep = Math.max(1, keepRecent);
        List<ChatMessage> systems = new ArrayList<>();
        List<ChatMessage> others = new ArrayList<>();
        for (ChatMessage m : messages) {
            if (m != null && "system".equals(m.getRole())) {
                systems.add(m);
            } else if (m != null) {
                others.add(m);
            }
        }
        if (others.size() <= keep) {
            return;
        }
        int cut = others.size() - keep;
        List<ChatMessage> early = others.subList(0, cut);
        String summary = summarize(early);
        List<ChatMessage> recent = new ArrayList<>(others.subList(cut, others.size()));
        messages.clear();
        messages.addAll(systems);
        messages.add(ChatMessage.system("[历史摘要]\n" + summary));
        messages.addAll(recent);
    }

    /** 粗估 token：约 4 字符 ≈ 1 token */
    public int estimateTokens(List<ChatMessage> messages) {
        if (messages == null) {
            return 0;
        }
        int chars = 0;
        for (ChatMessage m : messages) {
            if (m == null) {
                continue;
            }
            if (m.getContent() != null) {
                chars += m.getContent().length();
            }
            if (m.getReasoningContent() != null) {
                chars += m.getReasoningContent().length();
            }
            if (m.getToolCalls() != null) {
                for (ChatMessage.ToolCall tc : m.getToolCalls()) {
                    if (tc.getArgumentsJson() != null) {
                        chars += tc.getArgumentsJson().length();
                    }
                    if (tc.getName() != null) {
                        chars += tc.getName().length();
                    }
                }
            }
        }
        return Math.max(1, chars / 4);
    }

    /**
     * 将早期消息归纳为一条 system 摘要，供压缩后插入历史。
     */
    private String summarize(List<ChatMessage> early) {
        StringBuilder sb = new StringBuilder();
        sb.append("共 ").append(early.size()).append(" 条早期消息已压缩。要点：\n");
        int n = 0;
        for (ChatMessage m : early) {
            if (n >= 20) {
                sb.append("…\n");
                break;
            }
            String role = m.getRole() != null ? m.getRole() : "?";
            String content = m.getContent() != null ? m.getContent() : "";
            if (content.length() > 200) {
                content = content.substring(0, 200) + "…";
            }
            sb.append("- [").append(role).append("] ").append(content.replace('\n', ' ')).append('\n');
            n++;
        }
        return sb.toString().trim();
    }
}

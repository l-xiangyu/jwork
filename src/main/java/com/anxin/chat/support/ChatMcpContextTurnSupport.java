package com.anxin.chat.support;

import com.anxin.agent.domain.AgentConfig;
import com.anxin.mcp.service.IMcpService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 本轮 MCP Resource / Prompt 上下文注入（UI 选用后随聊天请求提交）。
 * <p>
 * 不注册 AgentTool；与附件注入同形态，拼进模型可见 user message。
 */
@Component
public class ChatMcpContextTurnSupport {

    private final IMcpService mcpService;

    public ChatMcpContextTurnSupport(IMcpService mcpService) {
        this.mcpService = mcpService;
    }

    /**
     * @param mcpContextRaw body.mcp_context：{ resources:[{server,uri}], prompts:[{server,name,arguments?}] }
     * @return 拼到用户消息末尾的后缀；无则空串
     */
    @SuppressWarnings("unchecked")
    public String prepareInjectSuffix(AgentConfig agentConfig, Object mcpContextRaw) {
        if (agentConfig == null || !agentConfig.isMcpEnabled()) {
            return "";
        }
        if (!(mcpContextRaw instanceof Map<?, ?> root)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        Object resourcesObj = root.get("resources");
        if (resourcesObj instanceof List<?> resources) {
            for (Object item : resources) {
                if (!(item instanceof Map<?, ?> m)) {
                    continue;
                }
                String server = str(m.get("server"), m.get("server_name"));
                String uri = str(m.get("uri"));
                String text = str(m.get("text"));
                if (server.isEmpty() || uri.isEmpty()) {
                    continue;
                }
                if (text.isEmpty()) {
                    try {
                        text = mcpService.readResource(server, uri);
                    } catch (Exception e) {
                        text = "(read failed: " + e.getMessage() + ")";
                    }
                }
                sb.append("\n\n<mcp_resource server=\"").append(escape(server))
                        .append("\" uri=\"").append(escape(uri)).append("\">\n")
                        .append(text != null ? text : "")
                        .append("\n</mcp_resource>");
            }
        }
        Object promptsObj = root.get("prompts");
        if (promptsObj instanceof List<?> prompts) {
            for (Object item : prompts) {
                if (!(item instanceof Map<?, ?> m)) {
                    continue;
                }
                String server = str(m.get("server"), m.get("server_name"));
                String name = str(m.get("name"), m.get("prompt_name"));
                if (server.isEmpty() || name.isEmpty()) {
                    continue;
                }
                Map<String, Object> arguments = Map.of();
                Object args = m.get("arguments");
                if (args instanceof Map<?, ?> am) {
                    arguments = (Map<String, Object>) am;
                }
                String text;
                try {
                    text = mcpService.getPrompt(server, name, arguments);
                } catch (Exception e) {
                    text = "(getPrompt failed: " + e.getMessage() + ")";
                }
                sb.append("\n\n<mcp_prompt server=\"").append(escape(server))
                        .append("\" name=\"").append(escape(name)).append("\">\n")
                        .append(text != null ? text : "")
                        .append("\n</mcp_prompt>");
            }
        }
        return sb.toString();
    }

    private static String str(Object... values) {
        for (Object v : values) {
            if (v != null && !String.valueOf(v).isBlank()) {
                return String.valueOf(v).trim();
            }
        }
        return "";
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;");
    }
}

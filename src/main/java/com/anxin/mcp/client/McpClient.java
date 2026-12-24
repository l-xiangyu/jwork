package com.anxin.mcp.client;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.mcp.domain.AiMcpServer;
import com.anxin.mcp.domain.vo.McpCallResult;
import com.anxin.mcp.domain.vo.McpPromptDef;
import com.anxin.mcp.domain.vo.McpResourceDef;
import com.anxin.mcp.domain.vo.McpToolDef;
import com.anxin.mcp.host.McpElicitationRegistry;
import com.anxin.mcp.host.McpSamplingRegistry;
import com.anxin.mcp.host.McpToolCallContext;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.spec.McpClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.ProtocolVersions;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 协议客户端门面：委托官方 Java SDK（{@code io.modelcontextprotocol.sdk:mcp:2.0.0}）。
 * <p>
 * 对齐 Current {@code 2025-11-25}：stdio + Streamable HTTP；headers/bearer 经出站请求头注入。
 * 生命周期：调用方 try-with-resources；{@link #close()} 会 graceful close（HTTP 侧 SDK 可发 DELETE Session）。
 * <p>
 * 依据：规格 §4.1 / §7 / §19.6；SDK README（MIT）；Transport Session MUST。
 */
public class McpClient implements AutoCloseable {

    private static final List<String> SUPPORTED_PROTOCOL_VERSIONS = List.of(
            ProtocolVersions.MCP_2025_11_25,
            ProtocolVersions.MCP_2025_06_18,
            ProtocolVersions.MCP_2025_03_26,
            ProtocolVersions.MCP_2024_11_05);

    private final ObjectMapper objectMapper;
    private final String serverName;
    private final String type;
    private final String url;
    private final String command;
    private final List<String> args;
    private final Map<String, String> env;
    private final Map<String, String> headers;

    private McpSyncClient syncClient;
    private boolean connected;
    private String serverInfo = "";
    private String protocolVersion = "";
    private String lastError = "";
    /** Host 挂载时注入；管理短连可为 null（不声明 elicitation） */
    private McpElicitationRegistry elicitationRegistry;
    /** Host 挂载时注入；管理短连可为 null（不声明 sampling） */
    private McpSamplingRegistry samplingRegistry;
    /** Host 会话 roots（file://）；空则不声明 roots 能力 */
    private List<McpSchema.Root> roots;
    /** OAuth access_token（独立存储注入；禁止写进模型上下文） */
    private String oauthAccessToken;

    /**
     * 从 DB 配置构造客户端（尚未连接）。
     *
     * @param config       服务器配置
     * @param objectMapper 解析 args/env/headers JSON（项目既有 Jackson）
     */
    public McpClient(AiMcpServer config, ObjectMapper objectMapper) {
        this(config, objectMapper, null, null, null, null);
    }

    public McpClient(AiMcpServer config, ObjectMapper objectMapper, McpElicitationRegistry elicitationRegistry) {
        this(config, objectMapper, elicitationRegistry, null, null, null);
    }

    public McpClient(AiMcpServer config,
                     ObjectMapper objectMapper,
                     McpElicitationRegistry elicitationRegistry,
                     String oauthAccessToken) {
        this(config, objectMapper, elicitationRegistry, null, null, oauthAccessToken);
    }

    /**
     * @param elicitationRegistry 非空则 initialize 声明 form+URL elicitation
     * @param samplingRegistry    非空且开关开启则声明 sampling
     * @param roots               非空则声明 roots 并应答 roots/list
     * @param oauthAccessToken    非空则出站自动带 Authorization Bearer
     */
    public McpClient(AiMcpServer config,
                     ObjectMapper objectMapper,
                     McpElicitationRegistry elicitationRegistry,
                     McpSamplingRegistry samplingRegistry,
                     List<McpSchema.Root> roots,
                     String oauthAccessToken) {
        this.objectMapper = objectMapper;
        this.serverName = config.getName();
        this.type = config.getType() == null ? "http" : config.getType().trim().toLowerCase();
        this.url = config.getUrl();
        this.command = config.getCommand();
        this.args = parseStringList(config.getArgs());
        this.env = parseStringMap(config.getEnv());
        this.headers = parseStringMap(config.getHeaders());
        this.elicitationRegistry = elicitationRegistry;
        this.samplingRegistry = samplingRegistry;
        this.roots = roots != null ? List.copyOf(roots) : List.of();
        this.oauthAccessToken = oauthAccessToken != null && !oauthAccessToken.isBlank()
                ? oauthAccessToken.trim() : null;
    }

    /**
     * initialize + notifications/initialized（由 SDK Lifecycle 完成）。
     *
     * @return 是否成功；失败时 {@link #getLastError()} 有人话原因
     */
    public boolean connect() {
        closeQuietly();
        lastError = "";
        try {
            McpClientTransport transport = buildTransport();
            Duration reqTimeout = Duration.ofSeconds(Math.max(1, Config.MCP_REQUEST_TIMEOUT_SECONDS));
            var builder = io.modelcontextprotocol.client.McpClient.sync(transport)
                    .requestTimeout(reqTimeout)
                    .initializationTimeout(reqTimeout)
                    .clientInfo(new McpSchema.Implementation("jai", "1.0.0"));

            boolean elicit = elicitationRegistry != null;
            boolean sampling = samplingRegistry != null && Config.MCP_SAMPLING_ENABLED;
            boolean rootsCap = Config.MCP_ROOTS_ENABLED && roots != null && !roots.isEmpty();
            if (elicit || sampling || rootsCap) {
                var caps = McpSchema.ClientCapabilities.builder();
                if (elicit) {
                    caps.elicitation(true, true);
                }
                if (sampling) {
                    caps.sampling();
                }
                if (rootsCap) {
                    caps.roots(true);
                }
                builder.capabilities(caps.build());
            }
            if (rootsCap) {
                builder.roots(roots);
            }
            if (elicit) {
                builder.elicitation(formReq -> {
                            ToolExecutionContext ctx = McpToolCallContext.get();
                            return elicitationRegistry.awaitForm(ctx, formReq);
                        })
                        .urlElicitation(urlReq -> {
                            ToolExecutionContext ctx = McpToolCallContext.get();
                            return elicitationRegistry.awaitUrl(ctx, urlReq);
                        });
            }
            if (sampling) {
                builder.sampling(req -> {
                    ToolExecutionContext ctx = McpToolCallContext.get();
                    return samplingRegistry.handle(ctx, req);
                });
            }

            this.syncClient = builder.build();
            McpSchema.InitializeResult init = this.syncClient.initialize();
            this.protocolVersion = init.protocolVersion() != null ? init.protocolVersion() : "";
            this.serverInfo = init.serverInfo() != null ? String.valueOf(init.serverInfo()) : "";
            this.connected = true;
            LogUtils.info("[MCP] 已连接 server=" + serverName + " type=" + type
                    + " protocol=" + protocolVersion
                    + " elicitation=" + elicit
                    + " sampling=" + sampling
                    + " roots=" + (rootsCap ? roots.size() : 0));
            return true;
        } catch (Exception e) {
            lastError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            LogUtils.warn("[MCP] 连接失败 server=" + serverName + " err=" + lastError);
            closeQuietly();
            connected = false;
            return false;
        }
    }

    /**
     * 列出工具（须已 connect）。分页由 SDK 内部处理到默认 listTools()。
     */
    public List<McpToolDef> listTools() {
        if (!connected || syncClient == null) {
            return List.of();
        }
        try {
            McpSchema.ListToolsResult result = syncClient.listTools();
            List<McpSchema.Tool> tools = result != null && result.tools() != null
                    ? result.tools() : List.of();
            List<McpToolDef> out = new ArrayList<>();
            for (McpSchema.Tool tool : tools) {
                if (tool == null || tool.name() == null || tool.name().isBlank()) {
                    continue;
                }
                McpToolDef def = new McpToolDef();
                def.setServerName(serverName);
                def.setName(tool.name());
                def.setDescription(tool.description() != null ? tool.description() : "");
                def.setInputSchema(tool.inputSchema() != null ? tool.inputSchema() : Map.of());
                out.add(def);
            }
            return out;
        } catch (Exception e) {
            lastError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            LogUtils.warn("[MCP] tools/list 失败 server=" + serverName + " err=" + lastError);
            return List.of();
        }
    }

    /**
     * 调用工具（须已 connect）。透传 content / isError / structuredContent。
     * Host 路径应先 {@link McpToolCallContext#set} 再调用，以便 elicitation 取到 listener。
     */
    public McpCallResult callTool(String toolName, Map<String, Object> arguments) {
        if (!connected || syncClient == null) {
            return new McpCallResult(false, "未连接: " + serverName);
        }
        try {
            McpSchema.CallToolResult result = syncClient.callTool(
                    new McpSchema.CallToolRequest(toolName, arguments != null ? arguments : Map.of()));
            boolean isError = Boolean.TRUE.equals(result.isError());
            String content = formatCallResult(result);
            return new McpCallResult(!isError, content);
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            lastError = msg;
            return new McpCallResult(false, "调用异常: " + msg);
        }
    }

    /**
     * resources/list（无能力或失败时返回空列表，不抛）。
     */
    public List<McpResourceDef> listResources() {
        if (!connected || syncClient == null) {
            return List.of();
        }
        try {
            McpSchema.ListResourcesResult result = syncClient.listResources();
            List<McpSchema.Resource> resources = result != null && result.resources() != null
                    ? result.resources() : List.of();
            List<McpResourceDef> out = new ArrayList<>();
            for (McpSchema.Resource r : resources) {
                if (r == null || r.uri() == null || r.uri().isBlank()) {
                    continue;
                }
                McpResourceDef def = new McpResourceDef();
                def.setServerName(serverName);
                def.setUri(r.uri());
                def.setName(r.name() != null ? r.name() : "");
                def.setTitle(r.title() != null ? r.title() : "");
                def.setDescription(r.description() != null ? r.description() : "");
                def.setMimeType(r.mimeType() != null ? r.mimeType() : "");
                out.add(def);
            }
            return out;
        } catch (Exception e) {
            lastError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            LogUtils.warn("[MCP] resources/list 失败 server={} err={}", serverName, lastError);
            return List.of();
        }
    }

    /**
     * resources/read → 拼成可读文本（text 优先；blob 标注省略）。
     */
    public String readResourceText(String uri) {
        if (!connected || syncClient == null) {
            return "";
        }
        if (uri == null || uri.isBlank()) {
            return "";
        }
        try {
            McpSchema.ReadResourceResult result = syncClient.readResource(
                    new McpSchema.ReadResourceRequest(uri.trim()));
            return formatResourceContents(result);
        } catch (Exception e) {
            lastError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            LogUtils.warn("[MCP] resources/read 失败 server={} uri={} err={}",
                    serverName, uri, lastError);
            return "";
        }
    }

    /**
     * prompts/list。
     */
    public List<McpPromptDef> listPrompts() {
        if (!connected || syncClient == null) {
            return List.of();
        }
        try {
            McpSchema.ListPromptsResult result = syncClient.listPrompts();
            List<McpSchema.Prompt> prompts = result != null && result.prompts() != null
                    ? result.prompts() : List.of();
            List<McpPromptDef> out = new ArrayList<>();
            for (McpSchema.Prompt p : prompts) {
                if (p == null || p.name() == null || p.name().isBlank()) {
                    continue;
                }
                McpPromptDef def = new McpPromptDef();
                def.setServerName(serverName);
                def.setName(p.name());
                def.setTitle(p.title() != null ? p.title() : "");
                def.setDescription(p.description() != null ? p.description() : "");
                List<Map<String, Object>> args = new ArrayList<>();
                if (p.arguments() != null) {
                    for (McpSchema.PromptArgument a : p.arguments()) {
                        if (a == null) {
                            continue;
                        }
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("name", a.name());
                        m.put("title", a.title());
                        m.put("description", a.description());
                        m.put("required", Boolean.TRUE.equals(a.required()));
                        args.add(m);
                    }
                }
                def.setArguments(args);
                out.add(def);
            }
            return out;
        } catch (Exception e) {
            lastError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            LogUtils.warn("[MCP] prompts/list 失败 server={} err={}", serverName, lastError);
            return List.of();
        }
    }

    /**
     * prompts/get → 拼成可注入对话的文本块。
     */
    public String getPromptText(String name, Map<String, Object> arguments) {
        if (!connected || syncClient == null) {
            return "";
        }
        if (name == null || name.isBlank()) {
            return "";
        }
        try {
            McpSchema.GetPromptResult result = syncClient.getPrompt(
                    new McpSchema.GetPromptRequest(name.trim(),
                            arguments != null ? arguments : Map.of()));
            return formatPromptResult(result);
        } catch (Exception e) {
            lastError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            LogUtils.warn("[MCP] prompts/get 失败 server={} name={} err={}",
                    serverName, name, lastError);
            return "";
        }
    }

    public boolean isConnected() {
        return connected;
    }

    public String getServerName() {
        return serverName;
    }

    public String getServerInfo() {
        return serverInfo;
    }

    /** 协商后的 protocolVersion；未连接为空串 */
    public String getProtocolVersion() {
        return protocolVersion;
    }

    /** 最近一次失败原因（connect/list/call） */
    public String getLastError() {
        return lastError;
    }

    public String getType() {
        return type;
    }

    public String getUrl() {
        return url;
    }

    public String getCommand() {
        return command;
    }

    @Override
    public void close() {
        closeQuietly();
        connected = false;
    }

    private McpClientTransport buildTransport() {
        if ("stdio".equals(type)) {
            if (command == null || command.isBlank()) {
                throw new ServiceException(400, "Stdio 类型需要 command");
            }
            ServerParameters.Builder params = ServerParameters.builder(command.trim());
            if (args != null && !args.isEmpty()) {
                params.args(args);
            }
            if (env != null && !env.isEmpty()) {
                params.env(env);
            }
            return new StdioClientTransport(params.build(), McpJsonDefaults.getMapper());
        }
        McpHttpEndpoint ep = McpHttpEndpoint.parse(url);
        Map<String, String> outboundHeaders = resolveOutboundHeaders();
        Duration connectTimeout = Duration.ofSeconds(Math.max(1, Config.MCP_CONNECT_TIMEOUT_SECONDS));
        HttpClientStreamableHttpTransport.Builder builder = HttpClientStreamableHttpTransport.builder(ep.baseUri())
                .endpoint(ep.endpoint())
                .connectTimeout(connectTimeout)
                .supportedProtocolVersions(SUPPORTED_PROTOCOL_VERSIONS);
        if (!outboundHeaders.isEmpty()) {
            builder.httpRequestCustomizer((reqBuilder, method, uri, body, ctx) -> {
                for (Map.Entry<String, String> h : outboundHeaders.entrySet()) {
                    if (h.getKey() != null && !h.getKey().isBlank() && h.getValue() != null) {
                        reqBuilder.header(h.getKey(), h.getValue());
                    }
                }
            });
        }
        return builder.build();
    }

    /**
     * Phase 1：{@code headers} 原样；若存在 {@code bearer} / {@code access_token} 键且无 Authorization，
     * 写成 {@code Authorization: Bearer …}（§4.1 bearer 快捷方式）。
     * Phase 4：若构造时注入了 OAuth access_token，优先写成 Bearer（不覆盖已显式配置的 Authorization）。
     */
    private Map<String, String> resolveOutboundHeaders() {
        Map<String, String> out = new LinkedHashMap<>();
        if (headers != null) {
            out.putAll(headers);
        }
        boolean hasAuth = out.keySet().stream().anyMatch(k -> k != null && "authorization".equalsIgnoreCase(k));
        if (!hasAuth && oauthAccessToken != null && !oauthAccessToken.isBlank()) {
            out.put("Authorization", "Bearer " + oauthAccessToken.trim());
            hasAuth = true;
        }
        if (!hasAuth) {
            String token = firstNonBlank(out.remove("bearer"), out.remove("access_token"), out.remove("Bearer"));
            if (token != null) {
                out.put("Authorization", "Bearer " + token.trim());
            }
        }
        return out;
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    private static String formatCallResult(McpSchema.CallToolResult result) {
        StringBuilder sb = new StringBuilder();
        if (result.content() != null) {
            for (McpSchema.Content c : result.content()) {
                if (c instanceof McpSchema.TextContent text) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(text.text() != null ? text.text() : "");
                } else if (c != null) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(String.valueOf(c));
                }
            }
        }
        if (result.structuredContent() != null) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append("structuredContent=").append(result.structuredContent());
        }
        return sb.toString();
    }

    private static String formatResourceContents(McpSchema.ReadResourceResult result) {
        if (result == null || result.contents() == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (McpSchema.ResourceContents c : result.contents()) {
            if (c instanceof McpSchema.TextResourceContents text) {
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append(text.text() != null ? text.text() : "");
            } else if (c instanceof McpSchema.BlobResourceContents blob) {
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append("[blob uri=").append(blob.uri())
                        .append(" mime=").append(blob.mimeType()).append(']');
            } else if (c != null) {
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append(String.valueOf(c));
            }
        }
        return sb.toString();
    }

    private static String formatPromptResult(McpSchema.GetPromptResult result) {
        if (result == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (result.description() != null && !result.description().isBlank()) {
            sb.append(result.description().trim());
        }
        if (result.messages() != null) {
            for (McpSchema.PromptMessage msg : result.messages()) {
                if (msg == null) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                String role = msg.role() != null ? msg.role().name().toLowerCase() : "user";
                sb.append('[').append(role).append("] ");
                if (msg.content() instanceof McpSchema.TextContent text) {
                    sb.append(text.text() != null ? text.text() : "");
                } else if (msg.content() != null) {
                    sb.append(String.valueOf(msg.content()));
                }
            }
        }
        return sb.toString();
    }

    private void closeQuietly() {
        if (syncClient != null) {
            try {
                syncClient.closeGracefully();
            } catch (Exception e) {
                try {
                    syncClient.close();
                } catch (Exception ignored) {
                    // ignore
                }
            }
            syncClient = null;
        }
        connected = false;
    }

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() {});
            return list != null ? list : List.of();
        } catch (Exception e) {
            LogUtils.warn("[MCP] 解析 args 失败: {}", e.getMessage());
            return List.of();
        }
    }

    private Map<String, String> parseStringMap(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            Map<String, String> map = objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
            return map != null ? map : Collections.emptyMap();
        } catch (Exception e) {
            LogUtils.warn("[MCP] 解析 env/headers 失败: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }
}

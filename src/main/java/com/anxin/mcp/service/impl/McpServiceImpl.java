package com.anxin.mcp.service.impl;

import com.anxin.common.utils.LogUtils;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.mcp.client.McpClient;
import com.anxin.mcp.client.McpClientFactory;
import com.anxin.mcp.domain.AiMcpServer;
import com.anxin.mcp.domain.vo.McpCallResult;
import com.anxin.mcp.domain.vo.McpPromptDef;
import com.anxin.mcp.domain.vo.McpResourceDef;
import com.anxin.mcp.domain.vo.McpServerVO;
import com.anxin.mcp.domain.vo.McpToolDef;
import com.anxin.mcp.host.McpElicitationRegistry;
import com.anxin.mcp.host.McpSamplingRegistry;
import com.anxin.mcp.mapper.AiMcpServerMapper;
import com.anxin.mcp.oauth.McpOAuthService;
import com.anxin.mcp.service.IMcpService;
import com.anxin.mcp.support.McpUserContext;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * MCP 服务实现：配置 CRUD + 主动测试 + 按需短连调用。
 */
@Service
public class McpServiceImpl implements IMcpService {

    private final AiMcpServerMapper mcpServerMapper;
    private final ObjectMapper objectMapper;
    private final McpElicitationRegistry elicitationRegistry;
    private final McpSamplingRegistry samplingRegistry;
    private final McpClientFactory clientFactory;
    private final McpOAuthService oauthService;

    public McpServiceImpl(AiMcpServerMapper mcpServerMapper,
                          ObjectMapper objectMapper,
                          McpElicitationRegistry elicitationRegistry,
                          McpSamplingRegistry samplingRegistry,
                          McpClientFactory clientFactory,
                          McpOAuthService oauthService) {
        this.mcpServerMapper = mcpServerMapper;
        this.objectMapper = objectMapper;
        this.elicitationRegistry = elicitationRegistry;
        this.samplingRegistry = samplingRegistry;
        this.clientFactory = clientFactory;
        this.oauthService = oauthService;
    }

    @Override
    public List<McpServerVO> listServers() {
        String userId = McpUserContext.currentUserId();
        List<AiMcpServer> rows = mcpServerMapper.selectVisible(userId);
        List<McpServerVO> list = new ArrayList<>();
        for (AiMcpServer row : rows) {
            // 列表不做连通探测；在线状态请点「测试」
            list.add(toServerVo(row));
        }
        return list;
    }

    @Override
    public boolean addServer(Map<String, Object> body) {
        String userId = McpUserContext.currentUserId();
        String name = requiredStr(body, "name");
        String type = strOrDefault(body.get("type"), "http").toLowerCase();
        validateTypeFields(type, body);

        AiMcpServer existing = mcpServerMapper.selectActiveByNameSourceOwner(
            name, McpUserContext.SOURCE_USER, userId);
        if (existing != null) {
            throw new ServiceException(400, "MCP 已存在: " + name);
        }

        AiMcpServer row = new AiMcpServer();
        row.setId(UUID.randomUUID().toString());
        row.setName(name);
        row.setSource(McpUserContext.SOURCE_USER);
        row.setType(type);
        row.setUrl(nullableStr(body.get("url")));
        row.setCommand(nullableStr(body.get("command")));
        row.setArgs(toJsonText(body.get("args")));
        row.setEnv(toJsonText(body.get("env")));
        row.setHeaders(toJsonText(body.get("headers")));
        row.setEnabled(1);
        row.setCreateBy(userId);
        row.setUpdateBy(userId);
        Date now = new Date();
        row.setCreateTime(now);
        row.setUpdateTime(now);
        row.setDelFlag("0");
        mcpServerMapper.insert(row);
        LogUtils.info("[MCP] 新增配置 name=" + name + " type=" + type);

        Map<String, Object> report = runTest(row);
        return Boolean.TRUE.equals(report.get("ok"));
    }

    @Override
    public void updateServer(Map<String, Object> body) {
        String userId = McpUserContext.currentUserId();
        String name = firstNonBlank(
            nullableStr(body.get("server_name")),
            nullableStr(body.get("name")));
        if (name == null || name.isBlank()) {
            throw new ServiceException(400, "缺少 server_name");
        }
        AiMcpServer row = requireUserOwned(name, userId);

        String type = body.get("type") != null
            ? strOrDefault(body.get("type"), row.getType()).toLowerCase()
            : row.getType();
        if (body.containsKey("type") || body.containsKey("url") || body.containsKey("command")) {
            Map<String, Object> check = new LinkedHashMap<>(body);
            check.putIfAbsent("url", row.getUrl());
            check.putIfAbsent("command", row.getCommand());
            validateTypeFields(type, check);
        }

        row.setType(type);
        if (body.containsKey("url")) {
            row.setUrl(nullableStr(body.get("url")));
        }
        if (body.containsKey("command")) {
            row.setCommand(nullableStr(body.get("command")));
        }
        if (body.containsKey("args")) {
            row.setArgs(toJsonText(body.get("args")));
        }
        if (body.containsKey("env")) {
            row.setEnv(toJsonText(body.get("env")));
        }
        if (body.containsKey("headers")) {
            row.setHeaders(toJsonText(body.get("headers")));
        }
        if (body.containsKey("enabled")) {
            row.setEnabled(toEnabled(body.get("enabled")));
        }
        row.setUpdateBy(userId);
        row.setUpdateTime(new Date());
        mcpServerMapper.updateById(row);
        LogUtils.info("[MCP] 更新配置 name=" + name);
    }

    @Override
    public void removeServer(String serverName) {
        String userId = McpUserContext.currentUserId();
        if (serverName == null || serverName.isBlank()) {
            throw new ServiceException(400, "缺少 server_name");
        }
        AiMcpServer row = requireUserOwned(serverName.trim(), userId);
        String tombstone = row.getName() + "__deleted__" + row.getId();
        mcpServerMapper.renameDeletedConflict(
            row.getName(), row.getSource(), row.getCreateBy(), tombstone);
        mcpServerMapper.softDeleteById(row.getId(), userId);
        LogUtils.info("[MCP] 软删配置 name=" + serverName);
    }

    @Override
    public Map<String, Object> testServer(String serverName) {
        String userId = McpUserContext.currentUserId();
        if (serverName == null || serverName.isBlank()) {
            throw new ServiceException(400, "缺少 server_name");
        }
        AiMcpServer row = mcpServerMapper.selectVisibleByName(serverName.trim(), userId);
        if (row == null) {
            throw new ServiceException(404, "服务器不存在: " + serverName);
        }
        // 停用也可测（只读探测，不改 enabled）
        return runTest(row);
    }

    @Override
    public Map<String, Object> connect(String serverName, String action) {
        // 兼容旧接口：disconnect 无状态可清，直接成功；connect 走测试精简结果
        Map<String, Object> result = new LinkedHashMap<>();
        if ("disconnect".equalsIgnoreCase(action)) {
            result.put("action", "disconnected");
            result.put("connected", false);
            result.put("msg", "已无常驻连接，无需断开");
            return result;
        }
        Map<String, Object> report = testServer(serverName);
        result.put("action", "connect");
        result.put("connected", Boolean.TRUE.equals(report.get("ok")));
        result.put("report", report);
        if (!Boolean.TRUE.equals(report.get("ok"))) {
            throw new ServiceException(500, String.valueOf(report.getOrDefault("error", "测试失败")));
        }
        return result;
    }

    @Override
    @SuppressWarnings("unchecked")
    public int importServers(Map<String, Object> body) {
        if (body == null || !(body.get("mcpServers") instanceof Map<?, ?> servers)) {
            throw new ServiceException(400, "缺少 mcpServers 字段");
        }
        int count = 0;
        for (Map.Entry<?, ?> entry : servers.entrySet()) {
            if (!(entry.getValue() instanceof Map<?, ?> cfgRaw)) {
                continue;
            }
            Map<String, Object> cfg = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : cfgRaw.entrySet()) {
                cfg.put(String.valueOf(e.getKey()), e.getValue());
            }
            cfg.put("name", String.valueOf(entry.getKey()));
            if (!cfg.containsKey("type")) {
                cfg.put("type", cfg.containsKey("command") ? "stdio" : "http");
            }
            try {
                addServer(cfg);
                count++;
            } catch (ServiceException ex) {
                LogUtils.warn("[MCP] 导入跳过 name=" + entry.getKey() + " reason=" + ex.getMessage());
            }
        }
        return count;
    }

    @Override
    public List<McpToolDef> listTools() {
        String userId = McpUserContext.currentUserId();
        List<AiMcpServer> rows = mcpServerMapper.selectVisible(userId);
        List<McpToolDef> all = new ArrayList<>();
        for (AiMcpServer row : rows) {
            if (!isEnabled(row)) {
                continue;
            }
            try (McpClient client = clientFactory.forAdmin(row, userId)) {
                if (!client.connect()) {
                    continue;
                }
                all.addAll(client.listTools());
            }
        }
        return all;
    }

    @Override
    public McpCallResult callTool(String serverName, String toolName, Map<String, Object> arguments) {
        if (serverName == null || serverName.isBlank()) {
            return new McpCallResult(false, "缺少 serverName");
        }
        if (toolName == null || toolName.isBlank()) {
            return new McpCallResult(false, "缺少 toolName");
        }
        String userId = McpUserContext.currentUserId();
        AiMcpServer row = mcpServerMapper.selectVisibleByName(serverName.trim(), userId);
        if (row == null) {
            return new McpCallResult(false, "服务器不存在: " + serverName);
        }
        if (!isEnabled(row)) {
            return new McpCallResult(false, "服务器未启用: " + serverName);
        }
        try (McpClient client = clientFactory.forAdmin(row, userId)) {
            if (!client.connect()) {
                return new McpCallResult(false, "连接失败: " + serverName);
            }
            return client.callTool(toolName.trim(), arguments);
        }
    }

    @Override
    public List<McpResourceDef> listResources(String serverName) {
        return withEnabledClients(serverName, client -> client.listResources());
    }

    @Override
    public String readResource(String serverName, String uri) {
        if (serverName == null || serverName.isBlank() || uri == null || uri.isBlank()) {
            throw new ServiceException(400, "server_name 与 uri 不能为空");
        }
        AiMcpServer row = requireEnabledVisible(serverName.trim());
        String userId = McpUserContext.currentUserId();
        try (McpClient client = clientFactory.forAdmin(row, userId)) {
            if (!client.connect()) {
                throw new ServiceException(400, "连接失败: " + client.getLastError());
            }
            return client.readResourceText(uri.trim());
        }
    }

    @Override
    public List<McpPromptDef> listPrompts(String serverName) {
        return withEnabledClients(serverName, client -> client.listPrompts());
    }

    @Override
    public String getPrompt(String serverName, String promptName, Map<String, Object> arguments) {
        if (serverName == null || serverName.isBlank() || promptName == null || promptName.isBlank()) {
            throw new ServiceException(400, "server_name 与 prompt_name 不能为空");
        }
        AiMcpServer row = requireEnabledVisible(serverName.trim());
        String userId = McpUserContext.currentUserId();
        try (McpClient client = clientFactory.forAdmin(row, userId)) {
            if (!client.connect()) {
                throw new ServiceException(400, "连接失败: " + client.getLastError());
            }
            return client.getPromptText(promptName.trim(), arguments);
        }
    }

    @Override
    public boolean resumeElicitation(String elicitId, String action, Map<String, Object> content) {
        String userId = McpUserContext.currentUserId();
        try {
            return elicitationRegistry.resume(elicitId, action, content, userId);
        } catch (SecurityException e) {
            throw new ServiceException(403, e.getMessage());
        }
    }

    @Override
    public boolean resumeSampling(String samplingId, String action, Map<String, Object> content) {
        String userId = McpUserContext.currentUserId();
        try {
            return samplingRegistry.resume(samplingId, action, content, userId);
        } catch (SecurityException e) {
            throw new ServiceException(403, e.getMessage());
        }
    }

    private AiMcpServer requireEnabledVisible(String serverName) {
        String userId = McpUserContext.currentUserId();
        AiMcpServer row = mcpServerMapper.selectVisibleByName(serverName, userId);
        if (row == null) {
            throw new ServiceException(404, "服务器不存在: " + serverName);
        }
        if (!isEnabled(row)) {
            throw new ServiceException(400, "服务器未启用: " + serverName);
        }
        return row;
    }

    private <T> List<T> withEnabledClients(String serverNameFilter,
                                           java.util.function.Function<McpClient, List<T>> fn) {
        String userId = McpUserContext.currentUserId();
        List<AiMcpServer> rows = mcpServerMapper.selectVisible(userId);
        List<T> all = new ArrayList<>();
        for (AiMcpServer row : rows) {
            if (!isEnabled(row)) {
                continue;
            }
            if (serverNameFilter != null && !serverNameFilter.isBlank()
                    && !serverNameFilter.trim().equals(row.getName())) {
                continue;
            }
            try (McpClient client = clientFactory.forAdmin(row, userId)) {
                if (!client.connect()) {
                    continue;
                }
                List<T> part = fn.apply(client);
                if (part != null) {
                    all.addAll(part);
                }
            }
        }
        return all;
    }

    // ── 内部 ──

    /**
     * 执行 initialize + tools/list，组装测试报告（用完即关）。
     */
    private Map<String, Object> runTest(AiMcpServer row) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("serverName", row.getName());
        report.put("source", row.getSource());
        report.put("type", row.getType());
        report.put("enabled", isEnabled(row));
        if ("stdio".equalsIgnoreCase(row.getType())) {
            report.put("endpoint", row.getCommand());
        } else {
            report.put("endpoint", row.getUrl());
        }
        report.put("ok", false);
        report.put("elapsedMs", 0);
        report.put("serverInfo", "");
        report.put("protocolVersion", "");
        report.put("toolCount", 0);
        report.put("tools", List.of());
        report.put("error", null);
        report.put("steps", new ArrayList<String>());

        @SuppressWarnings("unchecked")
        List<String> steps = (List<String>) report.get("steps");
        long start = System.currentTimeMillis();
        String userId = McpUserContext.currentUserId();
        try (McpClient client = clientFactory.forAdmin(row, userId)) {
            steps.add("开始 initialize…");
            if (!client.connect()) {
                String err = client.getLastError();
                report.put("error", err != null && !err.isBlank()
                        ? err
                        : "initialize 失败（请检查 URL/命令/鉴权）");
                steps.add("initialize 失败");
                // HTTP：补充 OAuth 发现提示（§4.1 测连失败→引导授权）
                if ("http".equalsIgnoreCase(row.getType())) {
                    Map<String, Object> authHint = oauthService.authHintForTest(row);
                    report.putAll(authHint);
                    if (Boolean.TRUE.equals(authHint.get("authRequired"))) {
                        steps.add("检测到需要鉴权（HTTP "
                                + authHint.get("probeStatus") + "）");
                        if (Boolean.TRUE.equals(authHint.get("oauthDiscoverable"))) {
                            steps.add("可走 OAuth：POST /api/mcp/oauth/start");
                        } else {
                            steps.add("未发现完整 OAuth 元数据，可改填 headers/bearer");
                        }
                    }
                }
                report.put("elapsedMs", System.currentTimeMillis() - start);
                return report;
            }
            steps.add("initialize 成功 protocol=" + client.getProtocolVersion());
            report.put("serverInfo", client.getServerInfo());
            report.put("protocolVersion", client.getProtocolVersion());

            steps.add("开始 tools/list…");
            List<McpToolDef> tools = client.listTools();
            List<Map<String, Object>> toolBriefs = new ArrayList<>();
            for (McpToolDef t : tools) {
                Map<String, Object> brief = new LinkedHashMap<>();
                brief.put("name", t.getName());
                brief.put("description", t.getDescription() != null ? t.getDescription() : "");
                if (t.getInputSchema() != null && !t.getInputSchema().isEmpty()) {
                    brief.put("inputSchema", t.getInputSchema());
                }
                toolBriefs.add(brief);
            }
            report.put("tools", toolBriefs);
            report.put("toolCount", toolBriefs.size());
            steps.add("tools/list 成功，共 " + toolBriefs.size() + " 个工具");
            report.put("ok", true);
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            report.put("error", msg);
            steps.add("异常: " + msg);
            LogUtils.warn("[MCP] 测试失败 name=" + row.getName() + " err=" + msg);
        }
        report.put("elapsedMs", System.currentTimeMillis() - start);
        return report;
    }

    private McpServerVO toServerVo(AiMcpServer row) {
        McpServerVO vo = new McpServerVO();
        vo.setId(row.getId());
        vo.setName(row.getName());
        vo.setType(row.getType());
        if ("stdio".equalsIgnoreCase(row.getType())) {
            vo.setUrl(row.getCommand() != null ? row.getCommand() : "");
        } else {
            vo.setUrl(row.getUrl() != null ? row.getUrl() : "");
        }
        vo.setEnabled(isEnabled(row));
        // 列表不探测：connected/toolCount 占位，前端以「测试」为准
        vo.setConnected(false);
        vo.setToolCount(0);
        vo.setSource(row.getSource());
        return vo;
    }

    private AiMcpServer requireUserOwned(String name, String userId) {
        AiMcpServer row = mcpServerMapper.selectActiveByNameSourceOwner(
            name, McpUserContext.SOURCE_USER, userId);
        if (row != null) {
            return row;
        }
        AiMcpServer system = mcpServerMapper.selectActiveByNameAndSource(
            name, McpUserContext.SOURCE_SYSTEM);
        if (system != null) {
            throw new ServiceException(403, "禁止修改或删除内置 MCP: " + name);
        }
        throw new ServiceException(404, "服务器不存在: " + name);
    }

    private void validateTypeFields(String type, Map<String, Object> body) {
        if (!"http".equals(type) && !"stdio".equals(type)) {
            throw new ServiceException(400, "type 仅支持 http 或 stdio");
        }
        if ("http".equals(type)) {
            String url = nullableStr(body.get("url"));
            if (url == null || url.isBlank()) {
                throw new ServiceException(400, "HTTP 类型需要 url");
            }
        } else {
            String command = nullableStr(body.get("command"));
            if (command == null || command.isBlank()) {
                throw new ServiceException(400, "Stdio 类型需要 command");
            }
        }
    }

    private static boolean isEnabled(AiMcpServer row) {
        return row.getEnabled() == null || row.getEnabled() == 1;
    }

    private String toJsonText(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String s) {
            return s.isBlank() ? null : s;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException e) {
            throw new ServiceException(400, "JSON 字段格式错误: " + e.getMessage());
        }
    }

    private static int toEnabled(Object value) {
        if (value instanceof Boolean b) {
            return b ? 1 : 0;
        }
        if (value instanceof Number n) {
            return n.intValue() != 0 ? 1 : 0;
        }
        String s = String.valueOf(value).trim();
        if ("0".equals(s) || "false".equalsIgnoreCase(s)) {
            return 0;
        }
        return 1;
    }

    private static String requiredStr(Map<String, Object> body, String key) {
        String v = nullableStr(body != null ? body.get(key) : null);
        if (v == null || v.isBlank()) {
            throw new ServiceException(400, "缺少 " + key);
        }
        return v.trim();
    }

    private static String nullableStr(Object v) {
        if (v == null) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() || "null".equalsIgnoreCase(s) ? null : s;
    }

    private static String strOrDefault(Object v, String defaultVal) {
        String s = nullableStr(v);
        return s != null ? s : defaultVal;
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a;
        }
        return b;
    }
}

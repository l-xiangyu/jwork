package com.anxin.mcp.oauth;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.mcp.domain.AiMcpOAuthToken;
import com.anxin.mcp.domain.AiMcpServer;
import com.anxin.mcp.mapper.AiMcpOAuthTokenMapper;
import com.anxin.mcp.mapper.AiMcpServerMapper;
import com.anxin.mcp.support.McpUserContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * MCP OAuth 编排：发现 → PKCE 授权 → 回调换票 → 刷新；token 仅存独立表。
 */
@Service
public class McpOAuthService {

    private static final String PENDING_KEY_SUFFIX = "mcp:oauth:pending:";

    private String pendingKey(String state) {
        String prefix = Config.REDIS_KEY_PREFIX != null ? Config.REDIS_KEY_PREFIX : "jai:";
        return prefix + PENDING_KEY_SUFFIX + state;
    }
    private final AiMcpServerMapper mcpServerMapper;
    private final AiMcpOAuthTokenMapper tokenMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final McpOAuthDiscovery discovery;

    public McpOAuthService(AiMcpServerMapper mcpServerMapper,
                           AiMcpOAuthTokenMapper tokenMapper,
                           StringRedisTemplate redis,
                           ObjectMapper objectMapper) {
        this.mcpServerMapper = mcpServerMapper;
        this.tokenMapper = tokenMapper;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.discovery = new McpOAuthDiscovery(objectMapper);
    }

    public Map<String, Object> clientMetadataDocument() {
        String clientId = clientMetadataUrl();
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("client_id", clientId);
        doc.put("client_name", "JAI MCP Host");
        doc.put("redirect_uris", List.of(callbackUrl()));
        doc.put("grant_types", List.of("authorization_code", "refresh_token"));
        doc.put("response_types", List.of("code"));
        doc.put("token_endpoint_auth_method", "none");
        doc.put("application_type", "web");
        return doc;
    }

    /**
     * 开始授权：返回浏览器打开的 authorizeUrl。
     */
    public Map<String, Object> startAuthorization(String serverName) {
        requirePublicBase();
        String userId = McpUserContext.currentUserId();
        AiMcpServer row = requireHttpServer(serverName, userId);
        McpOAuthDiscovery.ProbeResult probe = discovery.probeUnauthorized(row.getUrl());
        try {
            McpOAuthDiscovery.DiscoveryBundle bundle = discovery.discover(row.getUrl(), probe);
            String clientId = resolveClientId(bundle);
            String state = McpOAuthPkce.newState();
            String verifier = McpOAuthPkce.newCodeVerifier();
            String challenge = McpOAuthPkce.challengeS256(verifier);
            Map<String, Object> pending = new LinkedHashMap<>();
            pending.put("userId", userId);
            pending.put("serverId", row.getId());
            pending.put("serverName", row.getName());
            pending.put("resource", bundle.resource);
            pending.put("codeVerifier", verifier);
            pending.put("clientId", clientId);
            pending.put("tokenEndpoint", String.valueOf(bundle.asMetadata.get("token_endpoint")));
            pending.put("authorizationServer", bundle.authorizationServer);
            pending.put("redirectUri", callbackUrl());
            redis.opsForValue().set(pendingKey(state),
                    objectMapper.writeValueAsString(pending),
                    Duration.ofSeconds(Math.max(60, Config.MCP_OAUTH_PENDING_TTL_SECONDS)));

            String authEndpoint = String.valueOf(bundle.asMetadata.get("authorization_endpoint"));
            String authorizeUrl = McpOAuthDiscovery.buildAuthorizeUrl(
                    authEndpoint, clientId, callbackUrl(), state, challenge,
                    bundle.resource, bundle.challengeScopes);

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("authorizeUrl", authorizeUrl);
            out.put("serverName", row.getName());
            out.put("resource", bundle.resource);
            out.put("authorizationServer", bundle.authorizationServer);
            out.put("clientId", clientId);
            out.put("scopes", bundle.challengeScopes);
            out.put("probeStatus", probe.status);
            return out;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException(400, "OAuth 发现失败: " + e.getMessage());
        }
    }

    /**
     * 授权码回调：换票入库，返回前端回跳 URL。
     */
    public String handleCallback(String code, String state, String error, String errorDescription) {
        if (error != null && !error.isBlank()) {
            LogUtils.warn("[MCP-OAuth] AS 返回 error={} desc={}", error, errorDescription);
            return frontendReturnUrl(false, error);
        }
        if (code == null || code.isBlank() || state == null || state.isBlank()) {
            return frontendReturnUrl(false, "missing_code_or_state");
        }
        String raw = redis.opsForValue().get(pendingKey(state.trim()));
        redis.delete(pendingKey(state.trim()));
        if (raw == null || raw.isBlank()) {
            return frontendReturnUrl(false, "state_expired");
        }
        try {
            Map<String, Object> pending = objectMapper.readValue(raw, new TypeReference<Map<String, Object>>() {});
            Map<String, String> form = new LinkedHashMap<>();
            form.put("grant_type", "authorization_code");
            form.put("code", code.trim());
            form.put("redirect_uri", String.valueOf(pending.get("redirectUri")));
            form.put("client_id", String.valueOf(pending.get("clientId")));
            form.put("code_verifier", String.valueOf(pending.get("codeVerifier")));
            form.put("resource", String.valueOf(pending.get("resource")));
            Map<String, Object> tokenResp = discovery.exchangeToken(
                    String.valueOf(pending.get("tokenEndpoint")), form);
            saveToken(pending, tokenResp);
            return frontendReturnUrl(true, null);
        } catch (Exception e) {
            LogUtils.warn("[MCP-OAuth] 回调换票失败: {}", e.getMessage());
            return frontendReturnUrl(false, "token_exchange_failed");
        }
    }

    /**
     * 取可用 access_token（过期则 refresh）；无则 null。
     */
    public String resolveAccessToken(String userId, AiMcpServer row) {
        if (userId == null || userId.isBlank() || row == null || row.getId() == null) {
            return null;
        }
        AiMcpOAuthToken token = tokenMapper.selectActive(userId, row.getId());
        if (token == null || token.getAccessToken() == null || token.getAccessToken().isBlank()) {
            return null;
        }
        if (token.getExpiresAt() != null
                && token.getExpiresAt().getTime() < System.currentTimeMillis() + 30_000L) {
            if (token.getRefreshToken() == null || token.getRefreshToken().isBlank()
                    || token.getTokenEndpoint() == null || token.getTokenEndpoint().isBlank()) {
                return null;
            }
            try {
                Map<String, String> form = new LinkedHashMap<>();
                form.put("grant_type", "refresh_token");
                form.put("refresh_token", token.getRefreshToken());
                form.put("client_id", token.getClientId());
                if (token.getResource() != null && !token.getResource().isBlank()) {
                    form.put("resource", token.getResource());
                }
                Map<String, Object> tokenResp = discovery.exchangeToken(token.getTokenEndpoint(), form);
                Map<String, Object> pending = new LinkedHashMap<>();
                pending.put("userId", userId);
                pending.put("serverId", row.getId());
                pending.put("serverName", row.getName());
                pending.put("resource", token.getResource());
                pending.put("clientId", token.getClientId());
                pending.put("tokenEndpoint", token.getTokenEndpoint());
                pending.put("authorizationServer", token.getAuthorizationServer());
                saveToken(pending, tokenResp);
                AiMcpOAuthToken refreshed = tokenMapper.selectActive(userId, row.getId());
                return refreshed != null ? refreshed.getAccessToken() : null;
            } catch (Exception e) {
                LogUtils.warn("[MCP-OAuth] refresh 失败 server={} err={}", row.getName(), e.getMessage());
                return null;
            }
        }
        return token.getAccessToken();
    }

    public void revoke(String serverName) {
        String userId = McpUserContext.currentUserId();
        AiMcpServer row = requireHttpServer(serverName, userId);
        tokenMapper.softDelete(userId, row.getId(), userId);
    }

    public boolean hasToken(String userId, String serverId) {
        if (userId == null || serverId == null) {
            return false;
        }
        AiMcpOAuthToken t = tokenMapper.selectActive(userId, serverId);
        return t != null && t.getAccessToken() != null && !t.getAccessToken().isBlank();
    }

    /**
     * 测试报告用：探测 401 + 是否可发现 OAuth。
     */
    public Map<String, Object> authHintForTest(AiMcpServer row) {
        Map<String, Object> hint = new LinkedHashMap<>();
        hint.put("authRequired", false);
        hint.put("oauthDiscoverable", false);
        if (row == null || !"http".equalsIgnoreCase(row.getType())) {
            return hint;
        }
        McpOAuthDiscovery.ProbeResult probe = discovery.probeUnauthorized(row.getUrl());
        hint.put("probeStatus", probe.status);
        hint.put("authRequired", probe.unauthorized);
        if (probe.parsed != null && probe.parsed.resourceMetadata != null) {
            hint.put("resourceMetadata", probe.parsed.resourceMetadata);
            hint.put("challengeScope", probe.parsed.scope);
        }
        if (probe.unauthorized) {
            try {
                McpOAuthDiscovery.DiscoveryBundle bundle = discovery.discover(row.getUrl(), probe);
                hint.put("oauthDiscoverable", true);
                hint.put("authorizationServer", bundle.authorizationServer);
                hint.put("resource", bundle.resource);
            } catch (Exception e) {
                hint.put("oauthDiscoverable", false);
                hint.put("oauthDiscoverError", e.getMessage());
            }
        }
        String userId = null;
        try {
            userId = McpUserContext.currentUserId();
        } catch (Exception ignored) {
            // ignore
        }
        hint.put("hasStoredToken", userId != null && hasToken(userId, row.getId()));
        return hint;
    }

    private String resolveClientId(McpOAuthDiscovery.DiscoveryBundle bundle) throws Exception {
        Object cimd = bundle.asMetadata.get("client_id_metadata_document_supported");
        boolean cimdSupported = Boolean.TRUE.equals(cimd)
                || "true".equalsIgnoreCase(String.valueOf(cimd));
        String metadataUrl = clientMetadataUrl();
        if (cimdSupported) {
            return metadataUrl;
        }
        Object reg = bundle.asMetadata.get("registration_endpoint");
        if (reg != null && !String.valueOf(reg).isBlank()) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("client_name", "JAI MCP Host");
            body.put("redirect_uris", List.of(callbackUrl()));
            body.put("grant_types", List.of("authorization_code", "refresh_token"));
            body.put("response_types", List.of("code"));
            body.put("token_endpoint_auth_method", "none");
            Map<String, Object> regResp = discovery.registerDynamicClient(String.valueOf(reg), body);
            Object id = regResp.get("client_id");
            if (id == null || String.valueOf(id).isBlank()) {
                throw new IllegalStateException("DCR 未返回 client_id");
            }
            return String.valueOf(id);
        }
        // 无显式 CIMD/DCR：仍用 metadata URL（部分 AS 可拉取）
        return metadataUrl;
    }

    private void saveToken(Map<String, Object> pending, Map<String, Object> tokenResp) {
        String userId = String.valueOf(pending.get("userId"));
        String serverId = String.valueOf(pending.get("serverId"));
        AiMcpOAuthToken existing = tokenMapper.selectActive(userId, serverId);
        AiMcpOAuthToken row = new AiMcpOAuthToken();
        row.setId(existing != null ? existing.getId() : UUID.randomUUID().toString());
        row.setUserId(userId);
        row.setServerId(serverId);
        row.setServerName(String.valueOf(pending.get("serverName")));
        row.setResource(String.valueOf(pending.get("resource")));
        row.setAccessToken(String.valueOf(tokenResp.get("access_token")));
        Object refresh = tokenResp.get("refresh_token");
        if (refresh != null) {
            row.setRefreshToken(String.valueOf(refresh));
        } else if (existing != null) {
            row.setRefreshToken(existing.getRefreshToken());
        }
        Object type = tokenResp.get("token_type");
        row.setTokenType(type != null ? String.valueOf(type) : "Bearer");
        Object scope = tokenResp.get("scope");
        row.setScope(scope != null ? String.valueOf(scope) : null);
        Object expiresIn = tokenResp.get("expires_in");
        if (expiresIn != null) {
            try {
                long sec = Long.parseLong(String.valueOf(expiresIn));
                row.setExpiresAt(new Date(System.currentTimeMillis() + sec * 1000L));
            } catch (NumberFormatException ignored) {
                row.setExpiresAt(null);
            }
        }
        row.setClientId(String.valueOf(pending.get("clientId")));
        row.setTokenEndpoint(String.valueOf(pending.get("tokenEndpoint")));
        row.setAuthorizationServer(String.valueOf(pending.get("authorizationServer")));
        row.setCreateBy(userId);
        row.setUpdateBy(userId);
        if (row.getAccessToken() == null || row.getAccessToken().isBlank()
                || "null".equals(row.getAccessToken())) {
            throw new ServiceException(400, "token 响应缺少 access_token");
        }
        tokenMapper.upsert(row);
        LogUtils.info("[MCP-OAuth] token 已保存 userId={} server={}", userId, pending.get("serverName"));
    }

    private AiMcpServer requireHttpServer(String serverName, String userId) {
        if (serverName == null || serverName.isBlank()) {
            throw new ServiceException(400, "server_name 不能为空");
        }
        AiMcpServer row = mcpServerMapper.selectVisibleByName(serverName.trim(), userId);
        if (row == null) {
            throw new ServiceException(404, "服务器不存在: " + serverName);
        }
        if (!"http".equalsIgnoreCase(row.getType())) {
            throw new ServiceException(400, "仅 HTTP MCP 支持 OAuth；stdio 用 env");
        }
        if (row.getUrl() == null || row.getUrl().isBlank()) {
            throw new ServiceException(400, "缺少 URL");
        }
        return row;
    }

    private void requirePublicBase() {
        if (Config.MCP_OAUTH_PUBLIC_BASE_URL == null || Config.MCP_OAUTH_PUBLIC_BASE_URL.isBlank()) {
            throw new ServiceException(400,
                    "未配置 JAI_MCP_OAUTH_PUBLIC_BASE_URL，无法发起 OAuth");
        }
    }

    public static String publicBase() {
        String base = Config.MCP_OAUTH_PUBLIC_BASE_URL == null ? "" : Config.MCP_OAUTH_PUBLIC_BASE_URL.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base;
    }

    public static String callbackUrl() {
        String path = Config.MCP_OAUTH_CALLBACK_PATH;
        if (path == null || path.isBlank()) {
            path = "/api/mcp/oauth/callback";
        }
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        return publicBase() + path;
    }

    public static String clientMetadataUrl() {
        String path = Config.MCP_OAUTH_CLIENT_METADATA_PATH;
        if (path == null || path.isBlank()) {
            path = "/oauth/mcp-client-metadata.json";
        }
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        return publicBase() + path;
    }

    private static String frontendReturnUrl(boolean ok, String err) {
        String path = Config.MCP_OAUTH_FRONTEND_RETURN_PATH;
        if (path == null || path.isBlank()) {
            path = "/?mcp_oauth=1";
        }
        String url;
        if (path.startsWith("http://") || path.startsWith("https://")) {
            url = path;
        } else {
            if (!path.startsWith("/")) {
                path = "/" + path;
            }
            url = publicBase() + path;
        }
        String sep = url.contains("?") ? "&" : "?";
        if (ok) {
            return url + sep + "mcp_oauth=ok";
        }
        return url + sep + "mcp_oauth=error&reason=" + (err != null ? err : "unknown");
    }
}

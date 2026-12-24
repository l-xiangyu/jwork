package com.anxin.mcp.oauth;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP OAuth 发现与 token 交换（RFC9728 / RFC8414 / OIDC / RFC8707 / PKCE）。
 * 依据：https://modelcontextprotocol.io/specification/2025-11-25/basic/authorization
 */
public final class McpOAuthDiscovery {

    private final ObjectMapper objectMapper;
    private final HttpClient http;

    public McpOAuthDiscovery(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, Config.MCP_CONNECT_TIMEOUT_SECONDS)))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /**
     * 对 MCP HTTP 端点试探一次（空/非法体即可），捕获 401 的 WWW-Authenticate。
     */
    public ProbeResult probeUnauthorized(String mcpUrl) {
        ProbeResult r = new ProbeResult();
        r.mcpUrl = mcpUrl;
        if (mcpUrl == null || mcpUrl.isBlank()) {
            r.error = "缺少 MCP URL";
            return r;
        }
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(mcpUrl.trim()))
                    .timeout(Duration.ofSeconds(Math.max(1, Config.MCP_REQUEST_TIMEOUT_SECONDS)))
                    .header("Accept", "application/json, text/event-stream")
                    .header("Content-Type", "application/json")
                    .header("MCP-Protocol-Version", Config.MCP_PROTOCOL_VERSION_PREFERRED)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}"))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            r.status = resp.statusCode();
            r.wwwAuthenticate = resp.headers().allValues("WWW-Authenticate");
            r.parsed = McpWwwAuthenticate.parseFirst(r.wwwAuthenticate);
            r.unauthorized = r.status == 401 || r.status == 403;
            return r;
        } catch (Exception e) {
            r.error = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            return r;
        }
    }

    /**
     * 发现 Protected Resource Metadata，再发现 AS metadata。
     */
    public DiscoveryBundle discover(String mcpUrl, ProbeResult probe) throws Exception {
        DiscoveryBundle bundle = new DiscoveryBundle();
        bundle.resource = canonicalResource(mcpUrl);
        String prmUrl = null;
        if (probe != null && probe.parsed != null && probe.parsed.resourceMetadata != null
                && !probe.parsed.resourceMetadata.isBlank()) {
            prmUrl = probe.parsed.resourceMetadata.trim();
        }
        Map<String, Object> prm = null;
        List<String> tried = new ArrayList<>();
        if (prmUrl != null) {
            tried.add(prmUrl);
            prm = getJson(prmUrl);
        }
        if (prm == null) {
            for (String candidate : wellKnownPrmUrls(mcpUrl)) {
                tried.add(candidate);
                prm = getJsonQuiet(candidate);
                if (prm != null) {
                    prmUrl = candidate;
                    break;
                }
            }
        }
        if (prm == null) {
            throw new IllegalStateException("无法发现 Protected Resource Metadata，已尝试: " + tried);
        }
        bundle.prmUrl = prmUrl;
        bundle.prm = prm;
        Object resourceField = prm.get("resource");
        if (resourceField != null && !String.valueOf(resourceField).isBlank()) {
            bundle.resource = String.valueOf(resourceField).trim();
        }
        List<String> asList = stringList(prm.get("authorization_servers"));
        if (asList.isEmpty()) {
            throw new IllegalStateException("PRM 缺少 authorization_servers");
        }
        bundle.authorizationServer = asList.get(0);
        bundle.asMetadata = discoverAsMetadata(bundle.authorizationServer);
        if (probe != null && probe.parsed != null) {
            bundle.challengeScopes = probe.parsed.scopes();
        }
        if (bundle.challengeScopes.isEmpty()) {
            bundle.challengeScopes = stringList(prm.get("scopes_supported"));
        }
        return bundle;
    }

    public Map<String, Object> discoverAsMetadata(String issuer) throws Exception {
        URI base = URI.create(issuer.endsWith("/") ? issuer.substring(0, issuer.length() - 1) : issuer);
        List<String> urls = asMetadataUrls(base);
        Exception last = null;
        for (String u : urls) {
            try {
                Map<String, Object> meta = getJson(u);
                if (meta != null && meta.get("authorization_endpoint") != null
                        && meta.get("token_endpoint") != null) {
                    Object methods = meta.get("code_challenge_methods_supported");
                    if (!(methods instanceof List<?> list) || list.isEmpty()) {
                        throw new IllegalStateException(
                                "AS 未声明 code_challenge_methods_supported，按 MCP 规范拒绝继续: " + u);
                    }
                    boolean s256 = false;
                    for (Object m : list) {
                        if (m != null && "S256".equalsIgnoreCase(String.valueOf(m))) {
                            s256 = true;
                            break;
                        }
                    }
                    if (!s256) {
                        throw new IllegalStateException("AS 不支持 PKCE S256: " + u);
                    }
                    meta.put("_metadata_url", u);
                    return meta;
                }
            } catch (Exception e) {
                last = e;
                LogUtils.warn("[MCP-OAuth] AS metadata 失败 url={} err={}", u, e.getMessage());
            }
        }
        throw new IllegalStateException("无法发现 Authorization Server Metadata: "
                + (last != null ? last.getMessage() : issuer));
    }

    public Map<String, Object> exchangeToken(String tokenEndpoint,
                                             Map<String, String> form) throws Exception {
        return postForm(tokenEndpoint, form);
    }

    public Map<String, Object> registerDynamicClient(String registrationEndpoint,
                                                     Map<String, Object> body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest req = HttpRequest.newBuilder(URI.create(registrationEndpoint))
                .timeout(Duration.ofSeconds(Math.max(1, Config.MCP_REQUEST_TIMEOUT_SECONDS)))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("DCR 失败 HTTP " + resp.statusCode() + ": " + truncate(resp.body()));
        }
        return objectMapper.readValue(resp.body(), new TypeReference<Map<String, Object>>() {});
    }

    public static String canonicalResource(String mcpUrl) {
        URI u = URI.create(mcpUrl.trim());
        String path = u.getRawPath();
        if (path == null || path.isBlank()) {
            path = "/";
        }
        // RFC8707：resource 通常为 MCP server 的规范 URI（去掉 fragment）
        StringBuilder sb = new StringBuilder();
        sb.append(u.getScheme()).append("://").append(u.getRawAuthority()).append(path);
        if (u.getRawQuery() != null && !u.getRawQuery().isBlank()) {
            // 禁止把 token 放 query；若有 query 仍保留非机密部分，但不主动发明 query token
            sb.append('?').append(u.getRawQuery());
        }
        return sb.toString();
    }

    public static String buildAuthorizeUrl(String authorizationEndpoint,
                                           String clientId,
                                           String redirectUri,
                                           String state,
                                           String codeChallenge,
                                           String resource,
                                           List<String> scopes) {
        StringBuilder sb = new StringBuilder(authorizationEndpoint);
        sb.append(authorizationEndpoint.contains("?") ? '&' : '?');
        sb.append("response_type=code");
        sb.append("&client_id=").append(enc(clientId));
        sb.append("&redirect_uri=").append(enc(redirectUri));
        sb.append("&state=").append(enc(state));
        sb.append("&code_challenge=").append(enc(codeChallenge));
        sb.append("&code_challenge_method=S256");
        sb.append("&resource=").append(enc(resource));
        if (scopes != null && !scopes.isEmpty()) {
            sb.append("&scope=").append(enc(String.join(" ", scopes)));
        }
        return sb.toString();
    }

    private List<String> wellKnownPrmUrls(String mcpUrl) {
        URI u = URI.create(mcpUrl.trim());
        String origin = u.getScheme() + "://" + u.getRawAuthority();
        String path = u.getRawPath();
        if (path == null) {
            path = "";
        }
        List<String> list = new ArrayList<>();
        if (!path.isBlank() && !"/".equals(path)) {
            list.add(origin + "/.well-known/oauth-protected-resource" + path);
        }
        list.add(origin + "/.well-known/oauth-protected-resource");
        return list;
    }

    private static List<String> asMetadataUrls(URI issuer) {
        String origin = issuer.getScheme() + "://" + issuer.getRawAuthority();
        String path = issuer.getRawPath();
        if (path == null) {
            path = "";
        }
        while (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        List<String> list = new ArrayList<>();
        if (!path.isBlank()) {
            list.add(origin + "/.well-known/oauth-authorization-server" + path);
            list.add(origin + "/.well-known/openid-configuration" + path);
            list.add(origin + path + "/.well-known/openid-configuration");
        } else {
            list.add(origin + "/.well-known/oauth-authorization-server");
            list.add(origin + "/.well-known/openid-configuration");
        }
        return list;
    }

    private Map<String, Object> getJsonQuiet(String url) {
        try {
            return getJson(url);
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> getJson(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(Math.max(1, Config.MCP_REQUEST_TIMEOUT_SECONDS)))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + resp.statusCode() + " " + url);
        }
        return objectMapper.readValue(resp.body(), new TypeReference<Map<String, Object>>() {});
    }

    private Map<String, Object> postForm(String url, Map<String, String> form) throws Exception {
        StringBuilder body = new StringBuilder();
        for (Map.Entry<String, String> e : form.entrySet()) {
            if (body.length() > 0) {
                body.append('&');
            }
            body.append(enc(e.getKey())).append('=').append(enc(e.getValue() != null ? e.getValue() : ""));
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(Math.max(1, Config.MCP_REQUEST_TIMEOUT_SECONDS)))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("token 交换失败 HTTP " + resp.statusCode() + ": " + truncate(resp.body()));
        }
        return objectMapper.readValue(resp.body(), new TypeReference<Map<String, Object>>() {});
    }

    @SuppressWarnings("unchecked")
    private static List<String> stringList(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    out.add(String.valueOf(o).trim());
                }
            }
        } else if (raw instanceof String s && !s.isBlank()) {
            for (String p : s.split("\\s+")) {
                if (!p.isBlank()) {
                    out.add(p);
                }
            }
        }
        return out;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > 300 ? s.substring(0, 300) + "…" : s;
    }

    public static final class ProbeResult {
        public String mcpUrl;
        public int status;
        public boolean unauthorized;
        public List<String> wwwAuthenticate = List.of();
        public McpWwwAuthenticate.Parsed parsed = new McpWwwAuthenticate.Parsed();
        public String error;
    }

    public static final class DiscoveryBundle {
        public String resource;
        public String prmUrl;
        public Map<String, Object> prm = Map.of();
        public String authorizationServer;
        public Map<String, Object> asMetadata = Map.of();
        public List<String> challengeScopes = List.of();
    }
}

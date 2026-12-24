package com.anxin.mcp.controller;

import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.mcp.oauth.McpOAuthService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MCP OAuth：CIMD 元数据、发起授权、回调、撤销。
 */
@RestController
public class McpOAuthController extends BaseController {

    private final McpOAuthService oauthService;

    public McpOAuthController(McpOAuthService oauthService) {
        this.oauthService = oauthService;
    }

    /**
     * Client ID Metadata Document（CIMD）；须 permitAll，供 AS 拉取。
     * 路径与 {@link com.anxin.config.Config#MCP_OAUTH_CLIENT_METADATA_PATH} 默认一致。
     */
    @GetMapping(value = "/oauth/mcp-client-metadata.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> clientMetadata() {
        return oauthService.clientMetadataDocument();
    }

    /**
     * 发起授权。body：server_name。
     */
    @PostMapping("/api/mcp/oauth/start")
    public AjaxResult start(@RequestBody Map<String, Object> body) {
        if (body == null) {
            throw new ServiceException(400, "缺少请求体");
        }
        String serverName = body.get("server_name") == null ? null : String.valueOf(body.get("server_name"));
        return success(oauthService.startAuthorization(serverName));
    }

    /**
     * AS 浏览器回跳。permitAll；用 state 找回 user/server。
     */
    @GetMapping("/api/mcp/oauth/callback")
    public void callback(@RequestParam(value = "code", required = false) String code,
                         @RequestParam(value = "state", required = false) String state,
                         @RequestParam(value = "error", required = false) String error,
                         @RequestParam(value = "error_description", required = false) String errorDescription,
                         HttpServletResponse response) throws IOException {
        String redirect = oauthService.handleCallback(code, state, error, errorDescription);
        response.sendRedirect(redirect);
    }

    /**
     * 撤销本用户对该 server 的 token。
     */
    @PostMapping("/api/mcp/oauth/revoke")
    public AjaxResult revoke(@RequestBody Map<String, Object> body) {
        if (body == null) {
            throw new ServiceException(400, "缺少请求体");
        }
        String serverName = body.get("server_name") == null ? null : String.valueOf(body.get("server_name"));
        oauthService.revoke(serverName);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("revoked", true);
        data.put("server_name", serverName);
        return success(data);
    }
}

package com.anxin.mcp.client;

import com.anxin.mcp.domain.AiMcpServer;
import com.anxin.mcp.host.McpElicitationRegistry;
import com.anxin.mcp.host.McpRootsSupport;
import com.anxin.mcp.host.McpSamplingRegistry;
import com.anxin.mcp.oauth.McpOAuthService;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * 统一构造 {@link McpClient}：注入 OAuth Bearer、Host 能力（elicitation/sampling/roots）。
 */
@Component
public class McpClientFactory {

    private final ObjectMapper objectMapper;
    private final McpOAuthService oauthService;
    private final McpElicitationRegistry elicitationRegistry;
    private final McpSamplingRegistry samplingRegistry;

    public McpClientFactory(ObjectMapper objectMapper,
                            McpOAuthService oauthService,
                            McpElicitationRegistry elicitationRegistry,
                            McpSamplingRegistry samplingRegistry) {
        this.objectMapper = objectMapper;
        this.oauthService = oauthService;
        this.elicitationRegistry = elicitationRegistry;
        this.samplingRegistry = samplingRegistry;
    }

    /** 管理短连：带当前用户 OAuth token，不声明 elicitation/sampling/roots。 */
    public McpClient forAdmin(AiMcpServer row, String userId) {
        String token = oauthService.resolveAccessToken(userId, row);
        return new McpClient(row, objectMapper, null, null, null, token);
    }

    /**
     * Host 会话：OAuth + elicitation + sampling + 项目 roots。
     *
     * @param projectId 当前对话项目；用于 Roots 边界
     */
    public McpClient forHost(AiMcpServer row, String userId, String projectId) {
        String token = oauthService.resolveAccessToken(userId, row);
        List<McpSchema.Root> roots = McpRootsSupport.rootsForProject(projectId);
        return new McpClient(row, objectMapper, elicitationRegistry, samplingRegistry, roots, token);
    }

    /** @deprecated 用 {@link #forHost(AiMcpServer, String, String)} */
    @Deprecated
    public McpClient forHost(AiMcpServer row, String userId) {
        return forHost(row, userId, null);
    }
}

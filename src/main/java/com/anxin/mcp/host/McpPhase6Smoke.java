package com.anxin.mcp.host;

import com.anxin.agent.llm.ChatMessage;
import com.anxin.agent.llm.LlmFactory;
import com.anxin.config.Config;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/**
 * Phase 6 Sampling + Roots 自测（不启 Spring、不连远端 Server）。
 * 运行：mvn -q exec:java -Dexec.mainClass=com.anxin.mcp.host.McpPhase6Smoke
 */
public final class McpPhase6Smoke {

    private McpPhase6Smoke() {
    }

    public static void main(String[] args) throws Exception {
        String report = runAll();
        System.out.println(report);
        if (!report.contains("ALL_PASS")) {
            System.exit(1);
        }
    }

    public static String runAll() throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append(testRootsForProject()).append('\n');
        sb.append(testRootsRejectTraversal()).append('\n');
        sb.append(testSamplingMessagesConvert()).append('\n');
        sb.append(testSamplingRejectError()).append('\n');
        sb.append(testSamplingExecuteApproved()).append('\n');
        sb.append("ALL_PASS");
        return sb.toString();
    }

    private static String testRootsForProject() {
        String projectId = "mcp-phase6-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        List<McpSchema.Root> roots = McpRootsSupport.rootsForProject(projectId);
        if (!Config.MCP_ROOTS_ENABLED) {
            return "PASS roots skipped (disabled)";
        }
        if (roots.size() != 1) {
            throw new AssertionError("expected 1 root, got " + roots.size());
        }
        McpSchema.Root root = roots.get(0);
        if (root.uri() == null || !root.uri().startsWith("file:")) {
            throw new AssertionError("root uri must be file:// : " + root.uri());
        }
        Path under = Path.of(java.net.URI.create(root.uri()));
        Path workspace = com.anxin.workspace.support.WorkspacePathHelper.workspaceRoot();
        if (!under.startsWith(workspace)) {
            throw new AssertionError("root escapes workspace: " + under + " vs " + workspace);
        }
        return "PASS roots uri=" + root.uri();
    }

    private static String testRootsRejectTraversal() {
        List<McpSchema.Root> bad = McpRootsSupport.rootsForProject("../escape");
        if (!bad.isEmpty()) {
            throw new AssertionError("traversal projectId must yield empty roots");
        }
        List<McpSchema.Root> empty = McpRootsSupport.rootsForProject("");
        if (!empty.isEmpty()) {
            throw new AssertionError("blank projectId must yield empty roots");
        }
        return "PASS roots reject traversal/blank";
    }

    private static String testSamplingMessagesConvert() {
        List<McpSchema.SamplingMessage> msgs = List.of(
                new McpSchema.SamplingMessage(McpSchema.Role.USER, new McpSchema.TextContent("ping")),
                new McpSchema.SamplingMessage(McpSchema.Role.ASSISTANT, new McpSchema.TextContent("pong")));
        List<ChatMessage> chat = McpSamplingRegistry.toChatMessages(msgs, "sys");
        if (chat.size() != 3
                || !"system".equals(chat.get(0).getRole())
                || !"user".equals(chat.get(1).getRole())
                || !"assistant".equals(chat.get(2).getRole())) {
            throw new AssertionError("convert roles mismatch: " + chat);
        }
        if (!"ping".equals(chat.get(1).getContent())) {
            throw new AssertionError("user text lost");
        }
        return "PASS sampling message convert size=" + chat.size();
    }

    private static String testSamplingRejectError() {
        McpError err = McpSamplingRegistry.userRejected("User rejected sampling request");
        if (err.getJsonRpcError() == null || err.getJsonRpcError().code() == null
                || err.getJsonRpcError().code() != -1) {
            throw new AssertionError("reject code must be -1: " + err);
        }
        return "PASS sampling reject code=-1";
    }

    private static String testSamplingExecuteApproved() {
        LlmFactory factory = new LlmFactory(JsonMapper.builder().build());
        McpSamplingRegistry registry = new McpSamplingRegistry(factory);
        McpSchema.CreateMessageRequest req = McpSchema.CreateMessageRequest.builder()
                .messages(List.of(new McpSchema.SamplingMessage(
                        McpSchema.Role.USER, new McpSchema.TextContent("hello"))))
                .systemPrompt("be brief")
                .maxTokens(64)
                .build();
        McpSchema.CreateMessageResult result = registry.executeApprovedForSelftest(
                req, "mock", "ok-from-selftest");
        if (result == null || result.content() == null) {
            throw new AssertionError("missing result");
        }
        String text = result.content() instanceof McpSchema.TextContent t ? t.text() : "";
        if (!"ok-from-selftest".equals(text)) {
            throw new AssertionError("unexpected text: " + text);
        }
        if (result.role() != McpSchema.Role.ASSISTANT) {
            throw new AssertionError("role must be assistant");
        }
        return "PASS sampling executeApproved model=" + result.model();
    }
}

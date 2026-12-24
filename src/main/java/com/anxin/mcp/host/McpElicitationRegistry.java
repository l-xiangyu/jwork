package com.anxin.mcp.host;

import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * MCP Elicitation 暂停/恢复（与 ask_user 分工：本类只服务协议 elicitation/create）。
 * <p>
 * form：前端填 JSON content；URL：前端打开 url 后 accept/decline/cancel。
 */
@Component
public class McpElicitationRegistry {

    private final Map<String, CompletableFuture<McpSchema.ElicitResult>> pending = new ConcurrentHashMap<>();
    private final Map<String, String> elicitOwner = new ConcurrentHashMap<>();
    private final Map<String, String> projectElicit = new ConcurrentHashMap<>();

    /**
     * form 模式：发 SSE，阻塞到 resume。
     */
    public McpSchema.ElicitResult awaitForm(ToolExecutionContext ctx, McpSchema.ElicitFormRequest request) {
        if (ctx == null || request == null) {
            return decline();
        }
        String elicitId = newId();
        CompletableFuture<McpSchema.ElicitResult> future = register(elicitId, ctx);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("elicitId", elicitId);
        payload.put("mode", "form");
        payload.put("message", request.message() != null ? request.message() : "");
        payload.put("requestedSchema", request.requestedSchema() != null ? request.requestedSchema() : Map.of());
        payload.put("projectId", ctx.getProjectId());
        payload.put("serverHint", "mcp");
        emit(ctx, payload);
        return awaitResult(elicitId, future);
    }

    /**
     * URL 模式：发 SSE（含 url），阻塞到 resume。
     */
    public McpSchema.ElicitResult awaitUrl(ToolExecutionContext ctx, McpSchema.ElicitUrlRequest request) {
        if (ctx == null || request == null) {
            return decline();
        }
        String elicitId = newId();
        CompletableFuture<McpSchema.ElicitResult> future = register(elicitId, ctx);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("elicitId", elicitId);
        payload.put("mode", "url");
        payload.put("message", request.message() != null ? request.message() : "");
        payload.put("url", request.url() != null ? request.url() : "");
        payload.put("elicitationId", request.elicitationId() != null ? request.elicitationId() : "");
        payload.put("projectId", ctx.getProjectId());
        emit(ctx, payload);
        return awaitResult(elicitId, future);
    }

    /**
     * 用户提交：action=accept|decline|cancel；accept 时 content 为表单字段。
     */
    @SuppressWarnings("unchecked")
    public boolean resume(String elicitId, String action, Map<String, Object> content, String currentUserId) {
        if (elicitId == null || elicitId.isBlank()) {
            return false;
        }
        String id = elicitId.trim();
        String owner = elicitOwner.get(id);
        if (owner == null) {
            return false;
        }
        if (currentUserId == null || currentUserId.isBlank() || !owner.equals(currentUserId.trim())) {
            throw new SecurityException("无权回答该 MCP elicitation");
        }
        CompletableFuture<McpSchema.ElicitResult> future = pending.get(id);
        if (future == null) {
            return false;
        }
        McpSchema.ElicitResult.Action act = parseAction(action);
        Map<String, Object> body = content != null ? content : Map.of();
        boolean ok = future.complete(new McpSchema.ElicitResult(act, body));
        if (ok) {
            LogUtils.info("[mcp-elicit] resume elicitId={} action={} userId={}", id, act, currentUserId);
        }
        return ok;
    }

    public void cancelByProject(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return;
        }
        String id = projectElicit.remove(projectId.trim());
        if (id == null) {
            return;
        }
        elicitOwner.remove(id);
        CompletableFuture<McpSchema.ElicitResult> future = pending.remove(id);
        if (future != null) {
            future.complete(new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.CANCEL, Map.of()));
        }
    }

    private CompletableFuture<McpSchema.ElicitResult> register(String elicitId, ToolExecutionContext ctx) {
        if (ctx.getUserId() == null || ctx.getUserId().isBlank()) {
            throw new IllegalArgumentException("userId 不能为空");
        }
        CompletableFuture<McpSchema.ElicitResult> future = new CompletableFuture<>();
        pending.put(elicitId, future);
        elicitOwner.put(elicitId, ctx.getUserId().trim());
        if (ctx.getProjectId() != null && !ctx.getProjectId().isBlank()) {
            projectElicit.put(ctx.getProjectId().trim(), elicitId);
        }
        return future;
    }

    private McpSchema.ElicitResult awaitResult(String elicitId, CompletableFuture<McpSchema.ElicitResult> future) {
        try {
            return future.get(Config.ASK_USER_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            pending.remove(elicitId);
            elicitOwner.remove(elicitId);
            LogUtils.warn("[mcp-elicit] 超时 elicitId={}", elicitId);
            return cancel();
        } catch (Exception e) {
            pending.remove(elicitId);
            elicitOwner.remove(elicitId);
            LogUtils.warn("[mcp-elicit] 等待失败 elicitId={} err={}", elicitId, e.getMessage());
            return cancel();
        } finally {
            pending.remove(elicitId);
            elicitOwner.remove(elicitId);
        }
    }

    private static void emit(ToolExecutionContext ctx, Map<String, Object> payload) {
        ctx.getListener().onEvent("mcp_elicitation_required", payload);
        ctx.getListener().onEvent("log", Map.of(
                "message", "waiting_mcp_elicitation",
                "elicitId", payload.get("elicitId"),
                "mode", payload.get("mode")));
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static McpSchema.ElicitResult.Action parseAction(String action) {
        if (action == null) {
            return McpSchema.ElicitResult.Action.CANCEL;
        }
        return switch (action.trim().toLowerCase()) {
            case "accept" -> McpSchema.ElicitResult.Action.ACCEPT;
            case "decline" -> McpSchema.ElicitResult.Action.DECLINE;
            default -> McpSchema.ElicitResult.Action.CANCEL;
        };
    }

    private static McpSchema.ElicitResult decline() {
        return new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.DECLINE, Map.of());
    }

    private static McpSchema.ElicitResult cancel() {
        return new McpSchema.ElicitResult(McpSchema.ElicitResult.Action.CANCEL, Map.of());
    }
}

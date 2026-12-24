package com.anxin.mcp.host;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.workspace.support.WorkspacePathHelper;
import io.modelcontextprotocol.spec.McpSchema;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * MCP Roots：仅暴露当前会话项目工作区目录（file://），对齐规范 Trust & Safety。
 * 依据：<a href="https://modelcontextprotocol.io/specification/2025-11-25/client/roots">Roots</a>。
 */
public final class McpRootsSupport {

    private McpRootsSupport() {
    }

    /**
     * 为会话项目构造 roots；无 projectId / 关闭开关 / 越权失败 → 空列表（仍可声明能力，list 为空）。
     */
    public static List<McpSchema.Root> rootsForProject(String projectId) {
        if (!Config.MCP_ROOTS_ENABLED) {
            return List.of();
        }
        if (projectId == null || projectId.isBlank()) {
            return List.of();
        }
        try {
            Path dir = WorkspacePathHelper.projectDir(projectId.trim());
            WorkspacePathHelper.ensureUnderRoot(dir);
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
            }
            String uri = dir.toAbsolutePath().normalize().toUri().toString();
            if (!uri.startsWith("file:")) {
                LogUtils.warn("[McpRoots] 非 file:// URI 已拒绝: {}", uri);
                return List.of();
            }
            List<McpSchema.Root> roots = new ArrayList<>(1);
            roots.add(new McpSchema.Root(uri, "project:" + projectId.trim()));
            return roots;
        } catch (Exception e) {
            LogUtils.warn("[McpRoots] 构造失败 projectId={} err={}", projectId, e.getMessage());
            return List.of();
        }
    }
}

package com.anxin.agent.tool.impl;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.agent.support.spill.ToolResultVolume;
import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * read_files：批量读取工作区文本文件（每文件受字符上限约束）。
 */
@Component
public class WorkspaceReadFilesTool implements AgentTool {

    private final WorkspacePathAdapter pathAdapter;

    public WorkspaceReadFilesTool(WorkspacePathAdapter pathAdapter) {
        this.pathAdapter = pathAdapter;
    }

    @Override
    public String name() {
        return "read_files";
    }

    @Override
    public String description() {
        return "批量读取工作区文本文件；每个文件正文受字符上限约束。"
                + "多附件场景：对照 <attached_files> manifest 的 path 列表一次读多个，避免只读第一个。"
                + "Office/PDF 会自动抽文本；过大单文件请改用 read_file 分段或 query_json_file。";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{"paths":{"type":"array","items":{"type":"string"},"description":"相对路径列表"}},"required":["paths"]}
                """;
    }

    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) {
        ToolArgs.requireProject(ctx);
        List<String> paths = ToolArgs.strList(args.get("paths"));
        if (paths.isEmpty()) {
            return "错误：paths 不能为空";
        }
        int perFile = Config.WORKSPACE_READ_MAX_CHARS;
        StringBuilder sb = new StringBuilder();
        List<String> okPaths = new ArrayList<>();
        List<String> failPaths = new ArrayList<>();
        for (String path : paths) {
            sb.append("===== ").append(path).append(" =====\n");
            try {
                String text = pathAdapter.readText(ctx.getProjectId(), path);
                boolean truncated = text.length() > perFile;
                int returned = truncated ? perFile : text.length();
                LogUtils.info("[read_files] projectId={} path={} returnedChars={} extractChars={} truncated={}",
                        ctx.getProjectId(), path, returned, text.length(), truncated);
                okPaths.add(path);
                if (truncated) {
                    sb.append("[truncated total=").append(text.length())
                            .append(" returned=").append(perFile).append("]\n");
                    sb.append(text, 0, perFile).append('\n');
                } else {
                    sb.append(text).append('\n');
                }
            } catch (Exception e) {
                failPaths.add(path);
                LogUtils.warn("[read_files] projectId={} path={} 失败: {}",
                        ctx.getProjectId(), path, e.getMessage());
                sb.append("读取失败: ").append(e.getMessage()).append('\n');
            }
        }
        LogUtils.info("[read_files] projectId={} requested={} ok={} fail={} paths={} failPaths={}",
                ctx.getProjectId(), paths.size(), okPaths.size(), failPaths.size(), okPaths, failPaths);
        // 总输出再硬帽：文件数 × 单文件上限，额外留分隔开销
        int hardCap = Math.max(perFile, Math.min(paths.size() * perFile + 2000, perFile * 5 + 2000));
        return ToolResultVolume.cap(sb.toString(), hardCap);
    }
}

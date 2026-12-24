package com.anxin.agent.tool.impl;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.agent.support.spill.ToolResultVolume;
import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * read_file：读取工作区单个文本文件（支持 offset/max_chars，防整文件回灌）。
 */
@Component
public class WorkspaceReadFileTool implements AgentTool {

    private final WorkspacePathAdapter pathAdapter;

    public WorkspaceReadFileTool(WorkspacePathAdapter pathAdapter) {
        this.pathAdapter = pathAdapter;
    }

    @Override
    public String name() {
        return "read_file";
    }

    @Override
    public String description() {
        return "读取当前项目工作区单个文本文件（不是技能包）。"
                + "用户消息 <attached_files> 清单中的 path 用本工具按需精读；大文件传 offset/max_chars。"
                + "Office/PDF 会自动抽成文本再返回。"
                + "技能包内路径（如 references/*.md）请用 read_skills(skill_names, paths)。"
                + "JSON 大响应优先 query_json_file。";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{"path":{"type":"string","description":"项目内相对路径"},"offset":{"type":"integer","description":"字符偏移，默认 0"},"max_chars":{"type":"integer","description":"本次最多返回字符数，默认见配置上限"}},"required":["path"]}
                """;
    }

    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        ToolArgs.requireProject(ctx);
        String path = ToolArgs.str(args, "path");
        if (path.isEmpty()) {
            return "错误：path 不能为空";
        }
        final String content;
        try {
            content = pathAdapter.readText(ctx.getProjectId(), path);
        } catch (ServiceException e) {
            if (e.getCode() == 404) {
                LogUtils.warn("[read_file] projectId={} path={} 404: {}",
                        ctx.getProjectId(), path, e.getMessage());
                return "错误：" + e.getMessage()
                        + "。若目标是技能包内文件（如 references/*.md），请改用 "
                        + "read_skills(skill_names=[技能名], paths=[相对路径])；"
                        + "read_file 只能读当前项目工作区。";
            }
            throw e;
        }
        int total = content.length();
        int offset = parseNonNegativeInt(args, "offset", 0);
        int maxChars = parsePositiveInt(args, "max_chars", Config.WORKSPACE_READ_MAX_CHARS);
        maxChars = Math.min(maxChars, Config.WORKSPACE_READ_MAX_CHARS);
        if (maxChars <= 0) {
            maxChars = Config.WORKSPACE_READ_MAX_CHARS;
        }
        if (offset > total) {
            offset = total;
        }
        int end = Math.min(total, offset + maxChars);
        String slice = content.substring(offset, end);
        boolean truncated = end < total;
        int nextOffset = truncated ? end : total;
        LogUtils.info("[read_file] projectId={} path={} offset={} returnedChars={} extractChars={} truncated={} nextOffset={}",
                ctx.getProjectId(), path, offset, slice.length(), total, truncated, nextOffset);
        String header = "[file path=" + path
                + " offset=" + offset
                + " length=" + slice.length()
                + " total=" + total
                + " truncated=" + truncated
                + " next_offset=" + nextOffset
                + "]\n";
        // header 不计入业务正文上限：正文仍按 maxChars 切片；整体再做一次硬帽防异常
        return ToolResultVolume.cap(header + slice, Config.WORKSPACE_READ_MAX_CHARS + 200);
    }

    private static int parseNonNegativeInt(Map<String, Object> args, String key, int def) {
        if (args == null || args.get(key) == null) {
            return def;
        }
        try {
            Object raw = args.get(key);
            int v = raw instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(raw).trim());
            return Math.max(0, v);
        } catch (Exception e) {
            return def;
        }
    }

    private static int parsePositiveInt(Map<String, Object> args, String key, int def) {
        if (args == null || args.get(key) == null) {
            return def;
        }
        try {
            Object raw = args.get(key);
            int v = raw instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(raw).trim());
            return v > 0 ? v : def;
        } catch (Exception e) {
            return def;
        }
    }
}

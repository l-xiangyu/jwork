package com.anxin.agent.tool.impl;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * list_dir：列出工作区目录（以表为准）。
 */
@Component
public class WorkspaceListDirTool implements AgentTool {

    private final WorkspacePathAdapter pathAdapter;

    /**
     * @param pathAdapter 工作区路径适配器
     */
    public WorkspaceListDirTool(WorkspacePathAdapter pathAdapter) {
        this.pathAdapter = pathAdapter;
    }

    @Override
    public String name() {
        return "list_dir";
    }

    @Override
    public String description() {
        return "列出当前项目工作区目录（不是技能包）。"
                + "技能包内目录/文件请用 read_skills(skill_names, paths)。";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{"path":{"type":"string","description":"目录相对路径，默认 ."}},"required":[]}
                """;
    }

    /**
     * 列出目录下子项；文件夹名后缀 {@code /}。
     *
     * @return 名称列表，空目录返回提示文本
     */
    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) {
        ToolArgs.requireProject(ctx);
        String path = ToolArgs.str(args, "path");
        if (path.isEmpty()) {
            path = ".";
        }
        try {
            List<String> names = pathAdapter.listDir(ctx.getProjectId(), path);
            if (names.isEmpty()) {
                return "(空目录)";
            }
            return String.join("\n", names);
        } catch (ServiceException e) {
            if (e.getCode() == 404) {
                return "错误：" + e.getMessage()
                        + "。若目标是技能包内路径，请改用 read_skills(skill_names, paths)；"
                        + "list_dir 只能列当前项目工作区。";
            }
            throw e;
        }
    }
}

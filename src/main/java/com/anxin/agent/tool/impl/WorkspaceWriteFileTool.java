package com.anxin.agent.tool.impl;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * write_file：写入工作区文件（自动建父目录）。
 */
@Component
public class WorkspaceWriteFileTool implements AgentTool {

    private final WorkspacePathAdapter pathAdapter;

    /**
     * @param pathAdapter 工作区路径适配器
     */
    public WorkspaceWriteFileTool(WorkspacePathAdapter pathAdapter) {
        this.pathAdapter = pathAdapter;
    }

    @Override
    public String name() {
        return "write_file";
    }

    @Override
    public String description() {
        return "写入工作区文件（自动建父目录）";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{"path":{"type":"string"},"content":{"type":"string"}},"required":["path","content"]}
                """;
    }

    /**
     * 写入或覆盖文件，父目录不存在时自动创建。
     *
     * @return 操作结果说明
     */
    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        ToolArgs.requireProject(ctx);
        return pathAdapter.writeText(
                ctx.getProjectId(),
                ToolArgs.str(args, "path"),
                ToolArgs.str(args, "content"));
    }
}

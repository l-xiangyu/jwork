package com.anxin.agent.tool.impl;

import com.anxin.agent.support.corpus.WorkspaceCorpusConstants;
import com.anxin.agent.support.corpus.WorkspaceCorpusService;
import com.anxin.agent.support.stage.StageProgress;
import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * digest_workspace_files：对工作区文件做平台语料消化（抽取全文 + summary + 更新 INDEX）。
 */
@Component
public class DigestWorkspaceFilesTool implements AgentTool {

    private final WorkspaceCorpusService corpusService;

    public DigestWorkspaceFilesTool(WorkspaceCorpusService corpusService) {
        this.corpusService = corpusService;
    }

    @Override
    public String name() {
        return "digest_workspace_files";
    }

    @Override
    public String description() {
        return "将工作区文件消化为 jai_corpus 语料：每文件写 extract.txt（全文抽取）与 summary.md（目录/导读），并更新 jai_corpus/INDEX.md。"
                + "写报告/多文件分析前若 INDEX 缺失或材料有更新，应调用本工具。"
                + "入参 paths 为工作区相对路径列表（勿传 jai_corpus 自身）。";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","additionalProperties":false,"properties":{"paths":{"type":"array","items":{"type":"string"},"description":"要消化的工作区相对路径列表"}},"required":["paths"]}
                """;
    }

    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) {
        ToolArgs.requireProject(ctx);
        List<String> paths = ToolArgs.strList(args.get("paths"));
        if (paths.isEmpty()) {
            return "错误：paths 不能为空。请传入源文件相对路径列表。索引见 `"
                    + WorkspaceCorpusConstants.INDEX_MD + "`。";
        }
        List<WorkspaceCorpusService.CorpusSource> sources = new ArrayList<>();
        for (String p : paths) {
            if (p == null || p.isBlank()) {
                continue;
            }
            String path = p.trim();
            if (path.startsWith(WorkspaceCorpusConstants.ROOT + "/")
                    || path.equals(WorkspaceCorpusConstants.ROOT)) {
                continue;
            }
            sources.add(WorkspaceCorpusService.CorpusSource.ofWorkspace(path));
        }
        if (sources.isEmpty()) {
            return "错误：没有可消化的 paths（不能消化 jai_corpus 自身）。";
        }
        StageProgress.bind((event, data) -> ctx.getListener().onEvent(event, data));
        try {
            WorkspaceCorpusService.DigestResult result = corpusService.digest(ctx.getProjectId(), sources);
            return result.toToolMessage();
        } finally {
            StageProgress.unbind();
        }
    }
}

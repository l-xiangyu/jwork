package com.anxin.agent.support.corpus;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.agent.support.stage.StageProgress;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.file.support.DocumentTextExtractor;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作区文档语料：L1 全文抽取落盘 + L2 启发式 summary + INDEX。
 */
@Service
public class WorkspaceCorpusService {

    private final WorkspacePathAdapter pathAdapter;
    private final ObjectMapper objectMapper;

    public WorkspaceCorpusService(WorkspacePathAdapter pathAdapter, ObjectMapper objectMapper) {
        this.pathAdapter = pathAdapter;
        this.objectMapper = objectMapper;
    }

    /**
     * 对源文件列表做语料消化（覆盖写单文件产物，并合并 INDEX）。
     *
     * @param projectId 项目 id
     * @param sources   源描述（工作区相对 path + 可选磁盘路径/后缀）
     * @return 结果摘要（供日志/工具返回）
     */
    public DigestResult digest(String projectId, List<CorpusSource> sources) {
        if (projectId == null || projectId.isBlank()) {
            throw new ServiceException(400, "projectId 不能为空");
        }
        if (sources == null || sources.isEmpty()) {
            return DigestResult.empty();
        }
        String pid = projectId.trim();
        Map<String, ObjectNode> index = loadIndexMap(pid);
        List<String> ok = new ArrayList<>();
        List<String> fail = new ArrayList<>();
        int total = 0;
        for (CorpusSource src : sources) {
            if (src != null && src.sourcePath != null && !src.sourcePath.isBlank()) {
                total++;
            }
        }
        int idx = 0;
        StageProgress.documentRecognition("running",
                "文档抽取：准备消化 " + total + " 个文件", 0, Math.max(total, 1), null);
        for (CorpusSource src : sources) {
            if (src == null || src.sourcePath == null || src.sourcePath.isBlank()) {
                continue;
            }
            String sourcePath = src.sourcePath.trim();
            if (sourcePath.startsWith(WorkspaceCorpusConstants.ROOT + "/")
                    || sourcePath.equals(WorkspaceCorpusConstants.ROOT)) {
                continue; // 不消化语料自身
            }
            idx++;
            StageProgress.documentRecognition("running",
                    "文档抽取中：" + sourcePath + "（" + idx + "/" + total + "）",
                    idx, Math.max(total, 1), sourcePath);
            try {
                ObjectNode entry = digestOne(pid, src);
                index.put(sourcePath, entry);
                ok.add(sourcePath);
                LogUtils.info("[corpus] ok projectId={} source={} extractChars={} extract=`{}` summary=`{}`",
                        pid, sourcePath, entry.path("extractChars").asInt(0),
                        entry.path("extractPath").asString(""),
                        entry.path("summaryPath").asString(""));
            } catch (Exception e) {
                fail.add(sourcePath);
                ObjectNode err = objectMapper.createObjectNode();
                err.put("source", sourcePath);
                err.put("status", "error");
                err.put("error", e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
                err.put("extractPath", WorkspaceCorpusConstants.extractPath(sourcePath));
                err.put("summaryPath", WorkspaceCorpusConstants.summaryPath(sourcePath));
                index.put(sourcePath, err);
                LogUtils.warn("[corpus] fail projectId={} source={}: {}", pid, sourcePath, e.getMessage());
            }
        }
        persistIndex(pid, index);
        LogUtils.info("[corpus] done projectId={} ok={} fail={} totalIndex={}",
                pid, ok.size(), fail.size(), index.size());
        StageProgress.documentRecognition("done",
                "文档抽取完成：成功 " + ok.size() + "，失败 " + fail.size(),
                total, Math.max(total, 1), null);
        return new DigestResult(ok, fail, WorkspaceCorpusConstants.INDEX_MD, index.size());
    }

    private ObjectNode digestOne(String projectId, CorpusSource src) throws Exception {
        String sourcePath = src.sourcePath.trim();
        String text;
        String suffix = src.suffix;
        if (src.absolutePath != null && Files.isRegularFile(src.absolutePath)) {
            text = DocumentTextExtractor.extract(src.absolutePath, suffix);
        } else {
            // 经工作区读（Office/PDF 已在 pathAdapter 走抽取）
            text = pathAdapter.readText(projectId, sourcePath);
        }
        if (text == null) {
            text = "";
        }
        String extractRel = WorkspaceCorpusConstants.extractPath(sourcePath);
        String summaryRel = WorkspaceCorpusConstants.summaryPath(sourcePath);
        String metaRel = WorkspaceCorpusConstants.metaPath(sourcePath);
        pathAdapter.writeText(projectId, extractRel, text);
        String summary = WorkspaceCorpusSummarizer.buildSummaryMd(
                sourcePath, text, Config.CORPUS_SUMMARY_LEAD_CHARS, Config.CORPUS_TOC_MAX_LINES);
        pathAdapter.writeText(projectId, summaryRel, summary);
        ObjectNode meta = objectMapper.createObjectNode();
        meta.put("source", sourcePath);
        meta.put("extractChars", text.length());
        meta.put("extractPath", extractRel);
        meta.put("summaryPath", summaryRel);
        meta.put("status", "ok");
        meta.put("coverage", "extract_full");
        pathAdapter.writeText(projectId, metaRel, objectMapper.writeValueAsString(meta));
        return meta;
    }

    private Map<String, ObjectNode> loadIndexMap(String projectId) {
        Map<String, ObjectNode> map = new LinkedHashMap<>();
        try {
            String raw = pathAdapter.readText(projectId, WorkspaceCorpusConstants.INDEX_JSON);
            JsonNode root = objectMapper.readTree(raw);
            if (root != null && root.isArray()) {
                for (JsonNode n : root) {
                    if (n != null && n.isObject() && n.get("source") != null) {
                        String src = n.get("source").asString("");
                        if (!src.isBlank()) {
                            map.put(src, (ObjectNode) n);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // 无索引或损坏则从空开始
        }
        return map;
    }

    private void persistIndex(String projectId, Map<String, ObjectNode> index) {
        try {
            ArrayNode arr = objectMapper.createArrayNode();
            StringBuilder md = new StringBuilder();
            md.append("# jai_corpus INDEX\n\n");
            md.append("平台文档语料索引。写报告/分析前先读本文件与各 `summary.md`；")
                    .append("需要原文证据时再分段读对应 `extract.txt`（或源文件）。\n\n");
            md.append("| # | source | status | extract_chars | summary | extract |\n");
            md.append("|---|--------|--------|---------------|---------|---------|\n");
            int i = 1;
            for (ObjectNode n : index.values()) {
                arr.add(n);
                String source = n.path("source").asString("");
                String status = n.path("status").asString("");
                int chars = n.path("extractChars").asInt(0);
                String summary = n.path("summaryPath").asString("");
                String extract = n.path("extractPath").asString("");
                md.append("| ").append(i++).append(" | `").append(source).append("` | ")
                        .append(status).append(" | ").append(chars).append(" | `")
                        .append(summary).append("` | `").append(extract).append("` |\n");
                if ("error".equals(status)) {
                    md.append("  - error: ").append(n.path("error").asString("")).append('\n');
                }
            }
            md.append("\n共 ").append(index.size()).append(" 条。可用工具 `digest_workspace_files` 对 paths 重跑消化。\n");
            pathAdapter.writeText(projectId, WorkspaceCorpusConstants.INDEX_JSON,
                    objectMapper.writeValueAsString(arr));
            pathAdapter.writeText(projectId, WorkspaceCorpusConstants.INDEX_MD, md.toString());
        } catch (Exception e) {
            LogUtils.warn("[corpus] 写 INDEX 失败 projectId={}: {}", projectId, e.getMessage());
        }
    }

    /** 单次消化输入 */
    public static final class CorpusSource {
        public final String sourcePath;
        public final String suffix;
        public final Path absolutePath;

        public CorpusSource(String sourcePath, String suffix, Path absolutePath) {
            this.sourcePath = sourcePath;
            this.suffix = suffix;
            this.absolutePath = absolutePath;
        }

        public static CorpusSource ofWorkspace(String sourcePath) {
            return new CorpusSource(sourcePath, null, null);
        }
    }

    /** 消化结果 */
    public record DigestResult(List<String> okPaths, List<String> failPaths, String indexPath, int indexSize) {
        static DigestResult empty() {
            return new DigestResult(List.of(), List.of(), WorkspaceCorpusConstants.INDEX_MD, 0);
        }

        public String toToolMessage() {
            return "corpus digest done. ok=" + okPaths.size()
                    + " fail=" + failPaths.size()
                    + " indexSize=" + indexSize
                    + " index=`" + indexPath + "`"
                    + " okPaths=" + okPaths
                    + (failPaths.isEmpty() ? "" : " failPaths=" + failPaths);
        }
    }
}

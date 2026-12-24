package com.anxin.chat.support;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.agent.support.corpus.WorkspaceCorpusConstants;
import com.anxin.agent.support.corpus.WorkspaceCorpusService;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.file.support.DocumentTextExtractor;
import com.anxin.file.support.TempUploadStore;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.workspace.WorkspaceConstants;
import com.anxin.workspace.domain.AiWorkspaceFile;
import com.anxin.workspace.domain.vo.WorkspaceFileVO;
import com.anxin.workspace.mapper.AiWorkspaceFileMapper;
import com.anxin.workspace.service.IWorkspaceFileService;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 本轮聊天附件：绑定工作区 + 可选 jai_corpus 自动消化 + 清单注入。
 */
@Component
public class ChatAttachmentTurnSupport {

    private final IWorkspaceFileService workspaceFileService;
    private final AiWorkspaceFileMapper workspaceFileMapper;
    private final WorkspaceCorpusService corpusService;
    private final WorkspacePathAdapter pathAdapter;

    public ChatAttachmentTurnSupport(IWorkspaceFileService workspaceFileService,
                                     AiWorkspaceFileMapper workspaceFileMapper,
                                     WorkspaceCorpusService corpusService,
                                     WorkspacePathAdapter pathAdapter) {
        this.workspaceFileService = workspaceFileService;
        this.workspaceFileMapper = workspaceFileMapper;
        this.corpusService = corpusService;
        this.pathAdapter = pathAdapter;
    }

    /**
     * 绑定本轮新挂附件到项目根，并收集 {@code @} 文件，组装注入片段。
     *
     * @param projectId   项目业务 ID
     * @param attachments 请求体 attachments（可空）
     * @param mentionsRaw 请求体 mentions（可空）
     * @return 绑定后的附件列表 + 追加到用户消息的注入文本（可空）
     */
    public AttachPrepareResult prepare(String projectId,
                                       Object attachments,
                                       Object mentionsRaw) {
        if (projectId == null || projectId.isBlank()) {
            throw new ServiceException(400, "project_id 不能为空");
        }
        String pid = projectId.trim();
        List<Map<String, Object>> bound = new ArrayList<>();
        List<InjectItem> injectItems = new ArrayList<>();

        // ── 1) 本轮新挂附件：暂存 → 项目工作区根（parentId=null）──
        List<Map<String, Object>> attachList = coerceMapList(attachments);
        if (attachList.size() > Config.UPLOAD_MAX_FILE_COUNT) {
            throw new ServiceException(400, "单次附件不能超过 " + Config.UPLOAD_MAX_FILE_COUNT + " 个");
        }
        for (Map<String, Object> raw : attachList) {
            if (raw == null) {
                continue;
            }
            String fileKey = firstNonBlank(asString(raw.get("file_key")), asString(raw.get("fileKey")));
            String tempId = firstNonBlank(asString(raw.get("file_id")), asString(raw.get("fileId")));
            String workspaceIdHint = firstNonBlank(tempId, fileKey);
            AiWorkspaceFile existing = workspaceIdHint != null
                    ? workspaceFileMapper.selectById(workspaceIdHint) : null;
            if (existing != null && WorkspaceConstants.FILE_TYPE_FILE.equals(existing.getFileType())) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("file_id", existing.getId());
                item.put("file_name", existing.getName());
                item.put("file_size", existing.getSizes());
                bound.add(item);
                injectItems.add(toInjectItem(existing));
                continue;
            }
            if (fileKey == null || fileKey.isBlank()) {
                fileKey = tempId;
            }
            if (fileKey == null || fileKey.isBlank()) {
                throw new ServiceException(400, "附件缺少 file_key / file_id");
            }
            String resolvedKey = TempUploadStore.resolveFileKey(fileKey);
            if (resolvedKey == null) {
                throw new ServiceException(404, "暂存附件不存在: " + fileKey);
            }
            fileKey = resolvedKey;
            Map<String, Object> meta = TempUploadStore.readMeta(fileKey);
            if (meta == null) {
                throw new ServiceException(404, "暂存附件不存在: " + fileKey);
            }
            String displayName = firstNonBlank(asString(meta.get("file_name")),
                    asString(raw.get("file_name")), fileKey);
            Path tempPath = TempUploadStore.absolutePath(fileKey);
            if (!Files.isRegularFile(tempPath)) {
                throw new ServiceException(404, "暂存文件已丢失: " + fileKey);
            }
            try (InputStream in = Files.newInputStream(tempPath)) {
                long size = Files.size(tempPath);
                WorkspaceFileVO vo = workspaceFileService.upload(pid, null, displayName, in, size);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("file_id", vo.getId());
                item.put("file_name", vo.getName());
                item.put("file_size", vo.getSizes());
                bound.add(item);
                AiWorkspaceFile row = workspaceFileMapper.selectById(vo.getId());
                if (row != null && row.getFilePath() != null) {
                    injectItems.add(toInjectItem(row));
                }
            } catch (ServiceException e) {
                throw e;
            } catch (Exception e) {
                throw new ServiceException("绑定附件到工作区失败: " + e.getMessage());
            } finally {
                TempUploadStore.deleteQuietly(fileKey);
            }
        }

        // ── 2) mentions 里 @ 的项目文件 ──
        Set<String> already = new LinkedHashSet<>();
        for (Map<String, Object> b : bound) {
            if (b.get("file_id") != null) {
                already.add(String.valueOf(b.get("file_id")));
            }
        }
        for (String fileId : collectFileMentionIds(mentionsRaw)) {
            if (already.contains(fileId)) {
                continue;
            }
            AiWorkspaceFile row = workspaceFileMapper.selectById(fileId);
            if (row == null || !WorkspaceConstants.FILE_TYPE_FILE.equals(row.getFileType())) {
                continue;
            }
            if (row.getFilePath() == null || row.getFilePath().isBlank()) {
                continue;
            }
            already.add(fileId);
            injectItems.add(toInjectItem(row));
        }

        String injectText;
        if (Config.CORPUS_AUTO_DIGEST && !injectItems.isEmpty()) {
            List<WorkspaceCorpusService.CorpusSource> sources = new ArrayList<>(injectItems.size());
            for (InjectItem it : injectItems) {
                if (it.relativePath() == null || it.relativePath().isBlank()) {
                    continue;
                }
                sources.add(new WorkspaceCorpusService.CorpusSource(
                        it.relativePath(), it.suffix(), it.path()));
            }
            WorkspaceCorpusService.DigestResult digested = corpusService.digest(pid, sources);
            LogUtils.info("[attached_files] corpus projectId={} {}", pid, digested.toToolMessage());
            injectText = buildCorpusInjectText(pid, injectItems, digested);
        } else {
            injectText = buildInjectText(injectItems);
        }
        if (injectText != null && !injectItems.isEmpty()) {
            List<String> paths = new ArrayList<>(injectItems.size());
            for (InjectItem it : injectItems) {
                if (it.relativePath() != null && !it.relativePath().isBlank()) {
                    paths.add(it.relativePath());
                }
            }
            LogUtils.info("[attached_files] projectId={} count={} paths={}", pid, paths.size(), paths);
        }
        return new AttachPrepareResult(bound, injectText);
    }

    /**
     * 自动消化后：注入指向 jai_corpus INDEX + 源/语料 path 对照（不再冒充全文）。
     */
    private String buildCorpusInjectText(String projectId,
                                         List<InjectItem> items,
                                         WorkspaceCorpusService.DigestResult digested) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n\n<attached_files>\n");
        sb.append("本轮附件已做平台语料消化（jai_corpus）。写报告/分析请先读 `")
                .append(WorkspaceCorpusConstants.INDEX_MD)
                .append("` 与各文件 `summary.md`；需要原文证据时再分段读对应 `extract.txt`。\n");
        sb.append("源文件仍保留在工作区；禁止仅凭本块短清单下「材料不足」结论。\n\n");
        sb.append("## sources\n");
        for (InjectItem it : items) {
            if (it.relativePath() == null || it.relativePath().isBlank()) {
                continue;
            }
            String src = it.relativePath().trim();
            sb.append("- source=`").append(src).append("`")
                    .append(" summary=`").append(WorkspaceCorpusConstants.summaryPath(src)).append("`")
                    .append(" extract=`").append(WorkspaceCorpusConstants.extractPath(src)).append("`\n");
        }
        if (digested != null) {
            sb.append("\ncorpus: ok=").append(digested.okPaths().size())
                    .append(" fail=").append(digested.failPaths().size()).append('\n');
            if (!digested.failPaths().isEmpty()) {
                sb.append("failPaths=").append(digested.failPaths()).append('\n');
            }
        }
        sb.append("\n## INDEX (prefix)\n");
        try {
            String index = pathAdapter.readText(projectId, WorkspaceCorpusConstants.INDEX_MD);
            int limit = Math.min(Config.ATTACH_INJECT_MAX_CHARS, index != null ? index.length() : 0);
            if (index != null && limit > 0) {
                sb.append(index, 0, limit);
                if (index.length() > limit) {
                    sb.append("\n…(INDEX truncated; read full `")
                            .append(WorkspaceCorpusConstants.INDEX_MD).append("`)\n");
                }
            }
        } catch (Exception e) {
            sb.append("（INDEX 暂不可读: ").append(e.getMessage()).append("）\n");
        }
        sb.append("</attached_files>\n");
        return sb.toString();
    }

    private InjectItem toInjectItem(AiWorkspaceFile row) {
        String rel = resolveRelativePath(row);
        long size = row.getSizes() != null ? row.getSizes() : -1L;
        Path disk = Path.of(row.getFilePath()).normalize();
        return new InjectItem(rel, row.getSuffix(), disk, size);
    }

    /**
     * 自叶子沿 parentId 拼工作区相对路径（供 read_file）。
     */
    private String resolveRelativePath(AiWorkspaceFile file) {
        if (file == null || file.getName() == null || file.getName().isBlank()) {
            return "";
        }
        LinkedList<String> segs = new LinkedList<>();
        AiWorkspaceFile cur = file;
        int guard = 0;
        while (cur != null && guard++ < 64) {
            if (cur.getName() != null && !cur.getName().isBlank()) {
                segs.addFirst(cur.getName().trim());
            }
            String parentId = cur.getParentId();
            if (parentId == null || parentId.isBlank()) {
                break;
            }
            cur = workspaceFileMapper.selectById(parentId);
        }
        return String.join("/", segs);
    }

    /** 抽文本 → 清单 + 均分短预览 */
    private static String buildInjectText(List<InjectItem> items) {
        if (items == null || items.isEmpty()) {
            return null;
        }
        List<AttachedFilesInjectBuilder.Item> built = new ArrayList<>(items.size());
        for (InjectItem item : items) {
            String text = null;
            String err = null;
            try {
                text = DocumentTextExtractor.extract(item.path, item.suffix);
            } catch (ServiceException e) {
                err = e.getMessage();
            } catch (Exception e) {
                err = e.getMessage();
            }
            built.add(new AttachedFilesInjectBuilder.Item(
                    item.relativePath, item.suffix, item.sizeBytes, text, err));
        }
        return AttachedFilesInjectBuilder.build(
                built, Config.ATTACH_INJECT_MAX_CHARS, Config.ATTACH_INJECT_PREVIEW_PER_FILE);
    }

    @SuppressWarnings("unchecked")
    private static List<String> collectFileMentionIds(Object mentionsRaw) {
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        if (!(mentionsRaw instanceof List<?> list)) {
            return new ArrayList<>();
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) {
                continue;
            }
            Object attrsObj = m.get("attrs");
            Map<String, Object> attrs = attrsObj instanceof Map<?, ?> am
                    ? (Map<String, Object>) am : null;
            String type = firstNonBlank(asString(m.get("type")),
                    attrs != null ? asString(attrs.get("type")) : null);
            if (type == null) {
                continue;
            }
            String t = type.trim().toLowerCase();
            if (!("file".equals(t) || "project_file".equals(t) || "mention".equals(t))) {
                if (!"mention".equalsIgnoreCase(String.valueOf(m.get("type")))) {
                    continue;
                }
            }
            String attrsType = attrs != null ? asString(attrs.get("type")) : null;
            if (attrsType != null) {
                String at = attrsType.trim().toLowerCase();
                if (!("file".equals(at) || "project_file".equals(at))) {
                    continue;
                }
            } else if (!("file".equals(t) || "project_file".equals(t))) {
                continue;
            }
            Object dataObj = attrs != null ? attrs.get("data") : m.get("data");
            if (!(dataObj instanceof Map<?, ?> data)) {
                continue;
            }
            String id = firstNonBlank(
                    asString(data.get("file_id")),
                    asString(data.get("fileId")),
                    asString(data.get("id")));
            if (id != null && !id.isBlank()) {
                ids.add(id.trim());
            }
        }
        return new ArrayList<>(ids);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> coerceMapList(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : list) {
            if (o instanceof Map<?, ?> m) {
                out.add((Map<String, Object>) m);
            }
        }
        return out;
    }

    private static String asString(Object v) {
        return v == null ? null : String.valueOf(v).trim();
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    private record InjectItem(String relativePath, String suffix, Path path, long sizeBytes) {
    }

    /** 绑定与注入结果 */
    public record AttachPrepareResult(List<Map<String, Object>> boundAttachments, String injectSuffix) {
    }
}

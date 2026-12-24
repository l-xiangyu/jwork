package com.anxin.agent.support;

import com.anxin.common.utils.LogUtils;
import com.anxin.file.support.DocumentTextExtractor;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.workspace.WorkspaceConstants;
import com.anxin.workspace.domain.AiWorkspaceFile;
import com.anxin.workspace.domain.vo.WorkspaceFileVO;
import com.anxin.workspace.mapper.AiWorkspaceFileMapper;
import com.anxin.workspace.service.IWorkspaceFileService;
import com.anxin.workspace.support.WorkspacePathHelper;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 展示路径 ↔ {@code ai_workspace_file} 节点适配（Mapper 读盘，路径不下发）。
 */
@Component
public class WorkspacePathAdapter {

    private final AiWorkspaceFileMapper fileMapper;
    private final IWorkspaceFileService workspaceFileService;

    /**
     * @param fileMapper           工作区文件表 Mapper
     * @param workspaceFileService 文件读写服务
     */
    public WorkspacePathAdapter(AiWorkspaceFileMapper fileMapper,
                                IWorkspaceFileService workspaceFileService) {
        this.fileMapper = fileMapper;
        this.workspaceFileService = workspaceFileService;
    }

    /**
     * 解析项目内相对/展示路径到节点；"." / "" / "/" 表示根（返回 null 节点表示根）。
     *
     * @return 解析结果，含 dataId 与目标节点
     */
    public ResolvedNode resolve(String dataId, String relativePath) {
        String safeDataId = WorkspacePathHelper.requireSafeSegment(dataId, "dataId");
        List<String> segments = splitPath(relativePath);
        if (segments.isEmpty()) {
            return ResolvedNode.root(safeDataId);
        }
        String parentId = null;
        AiWorkspaceFile current = null;
        StringBuilder walked = new StringBuilder();
        for (String seg : segments) {
            if (!walked.isEmpty()) {
                walked.append('/');
            }
            walked.append(seg);
            AiWorkspaceFile found = fileMapper.selectSiblingByName(safeDataId, parentId, seg);
            if (found == null) {
                throw new ServiceException(404, "路径不存在: " + walked);
            }
            current = found;
            parentId = found.getId();
        }
        return ResolvedNode.of(safeDataId, current);
    }

    /**
     * 读取文件文本（经表节点；绝对路径不回传）。
     * Office/PDF 等走 {@link DocumentTextExtractor}，避免把二进制当 UTF-8 喂模型。
     *
     * @return UTF-8 文本内容（已抽取）
     */
    public String readText(String dataId, String relativePath) throws Exception {
        ResolvedNode node = resolve(dataId, relativePath);
        if (node.isRoot()) {
            throw new ServiceException(400, "不能读取根目录");
        }
        AiWorkspaceFile file = node.getFile();
        if (!WorkspaceConstants.FILE_TYPE_FILE.equals(file.getFileType())) {
            throw new ServiceException(400, "不是文件: " + relativePath);
        }
        String abs = file.getFilePath();
        if (abs == null || abs.isBlank()) {
            throw new ServiceException(500, "文件无物理路径: " + file.getName());
        }
        Path path = Path.of(abs).normalize();
        WorkspacePathHelper.ensureUnderRoot(path);
        if (!Files.exists(path)) {
            throw new ServiceException(404, "磁盘文件缺失: " + relativePath);
        }
        String name = file.getName() != null ? file.getName() : path.getFileName().toString();
        if (DocumentTextExtractor.isExtractable(file.getSuffix(), name)) {
            return DocumentTextExtractor.extract(path, file.getSuffix());
        }
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    /**
     * 永久删除工作区文件节点及磁盘文件（供 spill GC；无登录用户上下文）。
     * 路径不存在时静默忽略。
     *
     * @param dataId       项目 ID
     * @param relativePath 相对路径
     * @return true 若删除了节点
     */
    public boolean purgeFileQuietly(String dataId, String relativePath) {
        try {
            ResolvedNode node = resolve(dataId, relativePath);
            if (node.isRoot()) {
                return false;
            }
            AiWorkspaceFile file = node.getFile();
            if (file == null) {
                return false;
            }
            if (WorkspaceConstants.FILE_TYPE_FILE.equals(file.getFileType())
                    && file.getFilePath() != null && !file.getFilePath().isBlank()) {
                Path path = Path.of(file.getFilePath()).normalize();
                WorkspacePathHelper.ensureUnderRoot(path);
                try {
                    Files.deleteIfExists(path);
                } catch (Exception e) {
                    LogUtils.warn("[path-adapter] purge 删盘失败 path={}: {}", path, e.getMessage());
                }
            }
            fileMapper.hardDeleteById(file.getId());
            return true;
        } catch (ServiceException e) {
            if (e.getCode() == 404) {
                return false;
            }
            LogUtils.warn("[path-adapter] purge 失败 path={}: {}", relativePath, e.getMessage());
            return false;
        } catch (Exception e) {
            LogUtils.warn("[path-adapter] purge 异常 path={}: {}", relativePath, e.getMessage());
            return false;
        }
    }

    /**
     * 读取文件字节（经表节点；绝对路径不回传）。
     *
     * @return 展示文件名 + 内容字节
     */
    public FileBytes readBytes(String dataId, String relativePath) throws Exception {
        ResolvedNode node = resolve(dataId, relativePath);
        if (node.isRoot()) {
            throw new ServiceException(400, "不能读取根目录");
        }
        AiWorkspaceFile file = node.getFile();
        if (!WorkspaceConstants.FILE_TYPE_FILE.equals(file.getFileType())) {
            throw new ServiceException(400, "不是文件: " + relativePath);
        }
        String abs = file.getFilePath();
        if (abs == null || abs.isBlank()) {
            throw new ServiceException(500, "文件无物理路径: " + file.getName());
        }
        Path path = Path.of(abs);
        WorkspacePathHelper.ensureUnderRoot(path.normalize());
        if (!Files.exists(path)) {
            throw new ServiceException(404, "磁盘文件缺失: " + relativePath);
        }
        byte[] bytes = Files.readAllBytes(path);
        String name = file.getName() != null && !file.getName().isBlank()
                ? file.getName()
                : path.getFileName().toString();
        return new FileBytes(name, bytes);
    }

    /** 工作区文件字节与展示名（不下发绝对路径） */
    public static final class FileBytes {
        /** 展示文件名 */
        public final String name;
        /** 文件内容 */
        public final byte[] bytes;

        public FileBytes(String name, byte[] bytes) {
            this.name = name;
            this.bytes = bytes != null ? bytes : new byte[0];
        }
    }

    /**
     * 列目录：返回展示名列表（无绝对路径）。
     *
     * @return 子项名称，文件夹后缀 {@code /}
     */
    public List<String> listDir(String dataId, String relativePath) {
        ResolvedNode node = resolve(dataId, relativePath);
        String parentId = node.isRoot() ? null : node.getFile().getId();
        if (!node.isRoot() && !WorkspaceConstants.FILE_TYPE_FOLDER.equals(node.getFile().getFileType())) {
            throw new ServiceException(400, "不是目录: " + relativePath);
        }
        List<WorkspaceFileVO> children = workspaceFileService.listFiles(dataId, parentId);
        List<String> names = new ArrayList<>();
        for (WorkspaceFileVO vo : children) {
            String mark = WorkspaceConstants.FILE_TYPE_FOLDER.equals(vo.getFileType()) ? "/" : "";
            names.add(vo.getName() + mark);
        }
        return names;
    }

    /**
     * 写文件：自动建父目录节点；已存在则覆盖内容。
     *
     * @return 操作结果说明
     */
    public String writeText(String dataId, String relativePath, String content) throws Exception {
        String safeDataId = WorkspacePathHelper.requireSafeSegment(dataId, "dataId");
        List<String> segments = splitPath(relativePath);
        if (segments.isEmpty()) {
            throw new ServiceException(400, "写入路径不能为空");
        }
        String fileName = segments.get(segments.size() - 1);
        List<String> dirSegs = segments.subList(0, segments.size() - 1);
        String parentId = ensureFolders(safeDataId, dirSegs);
        AiWorkspaceFile existing = fileMapper.selectSiblingByName(safeDataId, parentId, fileName);
        byte[] bytes = (content != null ? content : "").getBytes(StandardCharsets.UTF_8);
        if (existing != null) {
            if (!WorkspaceConstants.FILE_TYPE_FILE.equals(existing.getFileType())) {
                throw new ServiceException(400, "目标是目录，不能写入: " + relativePath);
            }
            workspaceFileService.saveContent(existing.getId(), new ByteArrayInputStream(bytes), bytes.length);
            return "已覆盖写入: " + join(segments);
        }
        WorkspaceFileVO vo = workspaceFileService.upload(
                safeDataId, parentId, fileName, new ByteArrayInputStream(bytes), bytes.length);
        LogUtils.info("[path-adapter] 新建文件 name={} id={}", vo.getName(), vo.getId());
        return "已写入: " + join(segments);
    }

    /**
     * 沿路径分段逐级确保文件夹节点存在，返回最终父节点 id。
     *
     * @return 文件所在父目录的节点 id，无目录分段时返回 null
     */
    private String ensureFolders(String dataId, List<String> dirSegs) {
        String parentId = null;
        for (String seg : dirSegs) {
            AiWorkspaceFile found = fileMapper.selectSiblingByName(dataId, parentId, seg);
            if (found == null) {
                WorkspaceFileVO created = workspaceFileService.mkdir(dataId, parentId, seg);
                parentId = created.getId();
            } else {
                if (!WorkspaceConstants.FILE_TYPE_FOLDER.equals(found.getFileType())) {
                    throw new ServiceException(400, "路径分段不是目录: " + seg);
                }
                parentId = found.getId();
            }
        }
        return parentId;
    }

    /**
     * 将相对路径拆为安全分段；拒绝 {@code ..} 与绝对路径。
     *
     * @return 空列表表示根目录
     */
    static List<String> splitPath(String relativePath) {
        List<String> out = new ArrayList<>();
        if (relativePath == null || relativePath.isBlank()) {
            return out;
        }
        String normalized = relativePath.trim().replace('\\', '/');
        if (".".equals(normalized) || "./".equals(normalized) || "/".equals(normalized)) {
            return out;
        }
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.isEmpty() || ".".equals(normalized)) {
            return out;
        }
        for (String part : normalized.split("/")) {
            if (part == null || part.isBlank() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                throw new ServiceException(400, "路径不允许 ..");
            }
            out.add(WorkspacePathHelper.requireSafeDisplayName(part));
        }
        return out;
    }

    /** 用 {@code /} 拼接路径分段为展示路径 */
    private static String join(List<String> segments) {
        return String.join("/", segments);
    }

    /**
     * 解析结果。
     */
    public static final class ResolvedNode {
        private final String dataId;
        private final AiWorkspaceFile file;

        private ResolvedNode(String dataId, AiWorkspaceFile file) {
            this.dataId = dataId;
            this.file = file;
        }

        /** 根目录节点（file 为 null） */
        static ResolvedNode root(String dataId) {
            return new ResolvedNode(dataId, null);
        }

        /** 指向具体文件/文件夹节点 */
        static ResolvedNode of(String dataId, AiWorkspaceFile file) {
            return new ResolvedNode(dataId, file);
        }

        /** @return 是否表示项目根（无具体节点） */
        public boolean isRoot() {
            return file == null;
        }

        /** @return 项目 dataId */
        public String getDataId() {
            return dataId;
        }

        /** @return 解析到的文件表节点，根时为 null */
        public AiWorkspaceFile getFile() {
            return file;
        }
    }
}

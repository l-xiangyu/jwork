package com.anxin.file.support;

import com.anxin.file.FileConstants;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.workspace.support.WorkspacePathHelper;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 聊天附件「发送前」暂存（D26）。
 * <p>
 * 磁盘：{@code {WORKSPACE_ROOT}/_upload_tmp/{file_key}}  
 * 元数据：同目录 {@code {file_key}.json}  
 * 点发送后由 {@code ChatAttachmentTurnSupport} 迁入项目工作区并删除暂存。
 */
public final class TempUploadStore {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private TempUploadStore() {
    }

    /** 暂存根：与 ai_project_dialogue 平行，同属 WORKSPACE_ROOT 下 */
    public static Path tempRoot() {
        Path root = WorkspacePathHelper.workspaceRoot()
                .resolve(FileConstants.TEMP_DIR_SEGMENT)
                .normalize();
        // 防止配置被改成越出工作区根
        WorkspacePathHelper.ensureUnderRoot(root);
        return root;
    }

    /**
     * 写入暂存二进制 + meta。
     *
     * @return meta（file_id / file_key / file_name / …）
     */
    public static Map<String, Object> save(String displayName, String suffix, InputStream in, long sizeHint)
            throws IOException {
        // 磁盘名用 UUID，避免用户原名冲突/注入路径
        String id = UUID.randomUUID().toString().replace("-", "");
        String fileKey = (suffix == null || suffix.isBlank()) ? id : id + "." + suffix;
        Path abs = absolutePath(fileKey);
        Files.createDirectories(tempRoot());
        Files.copy(in, abs, StandardCopyOption.REPLACE_EXISTING);
        long size = sizeHint;
        try {
            size = Files.size(abs); // 以实际落盘为准
        } catch (IOException ignored) {
            // keep hint
        }
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("file_id", id);
        meta.put("file_key", fileKey);
        meta.put("file_name", displayName); // 展示名单独存，不写进磁盘文件名
        meta.put("file_extension", suffix);
        meta.put("file_size", size);
        meta.put("status", "temp");
        writeMeta(fileKey, meta);
        return meta;
    }

    /** 读元数据；无文件则 null（调用方判 404） */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> readMeta(String fileKey) {
        Path metaPath = metaPath(fileKey);
        if (!Files.isRegularFile(metaPath)) {
            return null;
        }
        try {
            return MAPPER.readValue(metaPath.toFile(), Map.class);
        } catch (Exception e) {
            throw new ServiceException("读取上传元数据失败: " + e.getMessage());
        }
    }

    /**
     * 将前端传来的 file_key 或裸 file_id 解析成真实暂存 key。
     * <p>
     * 磁盘名是 {@code {uuid}.{ext}}，元数据是 {@code {uuid}.{ext}.json}；
     * 旧前端若只传无后缀的 file_id，须在此反查，否则绑定必 404。
     *
     * @return 可 readMeta 的 file_key；找不到返回 null
     */
    public static String resolveFileKey(String idOrKey) {
        String safe = requireSafeKey(idOrKey);
        if (Files.isRegularFile(metaPath(safe))) {
            return safe;
        }
        Path root = tempRoot();
        if (!Files.isDirectory(root)) {
            return null;
        }
        // 裸 id → 匹配 {id}.xxx.json（xxx 为后缀）
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root, safe + ".*")) {
            for (Path p : stream) {
                String name = p.getFileName().toString();
                if (!name.endsWith(".json") || !Files.isRegularFile(p)) {
                    continue;
                }
                String key = name.substring(0, name.length() - ".json".length());
                if (key.isBlank() || key.equals(safe)) {
                    continue; // 已在上方用 requireSafeKey 处理过裸 key
                }
                if (Files.isRegularFile(absolutePath(key))) {
                    return key;
                }
            }
        } catch (IOException e) {
            throw new ServiceException("扫描暂存目录失败: " + e.getMessage());
        }
        return null;
    }

    /** 覆盖写元数据（report-uploads 补全后调用） */
    public static void writeMeta(String fileKey, Map<String, Object> meta) {
        try {
            Files.createDirectories(tempRoot());
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(metaPath(fileKey).toFile(), meta);
        } catch (Exception e) {
            throw new ServiceException("写入上传元数据失败: " + e.getMessage());
        }
    }

    /** 暂存二进制绝对路径（含穿越校验） */
    public static Path absolutePath(String fileKey) {
        String safe = requireSafeKey(fileKey);
        Path p = tempRoot().resolve(safe).normalize();
        if (!p.startsWith(tempRoot())) {
            throw new ServiceException(400, "路径越界");
        }
        return p;
    }

    /** 绑定进工作区后清理暂存（失败也尽量删，避免垃圾堆积） */
    public static void deleteQuietly(String fileKey) {
        try {
            Files.deleteIfExists(absolutePath(fileKey));
            Files.deleteIfExists(metaPath(fileKey));
        } catch (IOException ignored) {
            // best effort
        }
    }

    /** 禁止 .. / 斜杠，file_key 只能是单层文件名 */
    public static String requireSafeKey(String fileKey) {
        if (fileKey == null || fileKey.isBlank()) {
            throw new ServiceException(400, "file_key 不能为空");
        }
        String trimmed = fileKey.trim();
        if (trimmed.contains("..") || trimmed.contains("/") || trimmed.contains("\\")
                || trimmed.indexOf('\0') >= 0) {
            throw new ServiceException(400, "file_key 非法");
        }
        return trimmed;
    }

    /** 元数据文件与二进制同目录，后缀 .json */
    private static Path metaPath(String fileKey) {
        return absolutePath(fileKey + ".json");
    }
}

package com.anxin.file.service.impl;

import com.anxin.config.Config;
import com.anxin.file.service.IFileService;
import com.anxin.file.support.TempUploadStore;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.workspace.support.UploadAllowedSuffixes;
import com.anxin.workspace.support.WorkspacePathHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 聊天附件门面：发送前落到 {@code _upload_tmp}；发送后由 {@code ChatAttachmentTurnSupport} 绑进工作区根。
 */
@Service
public class FileServiceImpl implements IFileService {

    /**
     * 暂存上传：校验大小/后缀 → 写 _upload_tmp → 返回 path=file_key（兼容前端 useUpload）。
     */
    @Override
    public Map<String, Object> upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException(400, "上传内容为空");
        }
        // D26：单文件大小上限（默认 10MB）
        if (file.getSize() > Config.UPLOAD_MAX_FILE_BYTES) {
            throw new ServiceException(400, "文件超过大小限制 " + Config.UPLOAD_MAX_FILE_BYTES + " 字节");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            originalName = "unnamed";
        }
        // 只保留文件名，去掉浏览器可能带来的路径前缀
        int slash = Math.max(originalName.lastIndexOf('/'), originalName.lastIndexOf('\\'));
        if (slash >= 0 && slash < originalName.length() - 1) {
            originalName = originalName.substring(slash + 1);
        }
        String displayName = WorkspacePathHelper.requireSafeDisplayName(originalName);
        UploadAllowedSuffixes.assertFileNameAllowed(displayName);
        String suffix = WorkspacePathHelper.extractSuffix(displayName);
        try {
            // 写入暂存目录 + .json 元数据（此时还没有 projectId）
            Map<String, Object> meta = TempUploadStore.save(
                    displayName, suffix, file.getInputStream(), file.getSize());
            Map<String, Object> data = new LinkedHashMap<>(meta);
            // useUpload.js 读 response.data.path 当作后续 report 的 file_key
            data.put("path", meta.get("file_key"));
            return data;
        } catch (IOException e) {
            throw new ServiceException("写暂存文件失败: " + e.getMessage());
        }
    }

    /**
     * 报告上传完成：按 file_key 更新暂存元数据，回传 file_id 列表。
     */
    @Override
    public List<Map<String, Object>> reportUploads(List<Map<String, Object>> files) {
        if (files == null || files.isEmpty()) {
            throw new ServiceException(400, "files 不能为空");
        }
        // D26：单次最多 10 个
        if (files.size() > Config.UPLOAD_MAX_FILE_COUNT) {
            throw new ServiceException(400, "单次上传不能超过 " + Config.UPLOAD_MAX_FILE_COUNT + " 个文件");
        }
        List<Map<String, Object>> result = new ArrayList<>(files.size());
        for (Map<String, Object> item : files) {
            if (item == null) {
                throw new ServiceException(400, "files 项无效");
            }
            String fileKey = TempUploadStore.requireSafeKey(asString(item.get("file_key")));
            Map<String, Object> meta = TempUploadStore.readMeta(fileKey);
            if (meta == null) {
                throw new ServiceException(404, "文件不存在: " + fileKey);
            }
            // 用前端上报的展示名/后缀/大小覆盖暂存 meta（更贴近用户侧）
            String reportName = asString(item.get("file_name"));
            if (reportName != null && !reportName.isBlank()) {
                meta.put("file_name", WorkspacePathHelper.requireSafeDisplayName(reportName));
            }
            String reportExt = asString(item.get("file_extension"));
            if (reportExt != null && !reportExt.isBlank()) {
                String ext = reportExt.trim().toLowerCase();
                if (ext.startsWith(".")) {
                    ext = ext.substring(1);
                }
                meta.put("file_extension", ext);
            }
            Long reportSize = asLong(item.get("file_size"));
            if (reportSize != null && reportSize >= 0) {
                meta.put("file_size", reportSize);
            }
            TempUploadStore.writeMeta(fileKey, meta);
            result.add(toReportItem(meta));
        }
        return result;
    }

    /** 组装 report 出参（snake_case，对齐前端） */
    private static Map<String, Object> toReportItem(Map<String, Object> meta) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("file_id", meta.get("file_id"));
        item.put("file_key", meta.get("file_key"));
        item.put("file_name", meta.get("file_name"));
        item.put("file_size", meta.get("file_size"));
        item.put("file_extension", meta.get("file_extension"));
        return item;
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    private static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        String s = String.valueOf(value).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            throw new ServiceException(400, "file_size 非法");
        }
    }
}

package com.anxin.file.controller;

import com.anxin.file.service.IFileService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 聊天附件 HTTP 门面（D26）：仅暂存上传 + report。
 * <p>
 * 真实路径均为 {@code /api/v1/file/*}（前端 axios 勿再叠一层 /api）。
 * 读内容走工作区 {@code /api/ws/file/content}，不在此门面提供 download/content。
 */
@RestController
@RequestMapping("/api/v1/file")
public class FileController extends BaseController {

    private final IFileService fileService;

    public FileController(IFileService fileService) {
        this.fileService = fileService;
    }

    /** 暂存上传；data.path = file_key，兼容 useUpload.js */
    @PostMapping("/upload")
    public AjaxResult upload(@RequestParam("file") MultipartFile file) {
        return success(fileService.upload(file));
    }

    /** 报告上传完成，回填/确认元数据并返回 file_id */
    @PostMapping("/report-uploads")
    @SuppressWarnings("unchecked")
    public AjaxResult reportUploads(@RequestBody Map<String, Object> body) {
        Object raw = body == null ? null : body.get("files");
        if (!(raw instanceof List)) {
            throw new ServiceException(400, "files 必须为数组");
        }
        List<Map<String, Object>> files = new ArrayList<>();
        for (Object item : (List<?>) raw) {
            if (!(item instanceof Map)) {
                throw new ServiceException(400, "files 项须为对象");
            }
            files.add((Map<String, Object>) item);
        }
        return success(fileService.reportUploads(files));
    }
}

package com.anxin.file.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 聊天附件门面：暂存上传、report；绑定工作区由 {@link com.anxin.chat.support.ChatAttachmentTurnSupport} 协作。
 */
public interface IFileService {

    /**
     * 暂存上传（尚无项目）。
     *
     * @param file 上传内容
     * @return snake_case 字段，含 path/file_key/file_id
     */
    Map<String, Object> upload(MultipartFile file);

    /**
     * 报告上传完成：刷新元数据并返回列表。
     *
     * @param files 上报项
     * @return 报告结果
     */
    List<Map<String, Object>> reportUploads(List<Map<String, Object>> files);
}

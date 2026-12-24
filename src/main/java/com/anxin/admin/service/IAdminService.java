package com.anxin.admin.service;

import com.anxin.admin.domain.vo.AuditLogItemVO;
import com.anxin.admin.domain.vo.ModelItemVO;

import java.util.List;
import java.util.Map;

/**
 * 管理后台：模型配置 + 系统信息 + 审计查询。
 */
public interface IAdminService {

    /**
     * 模型列表；status 可选（如 active）。
     */
    List<ModelItemVO> listModels(String status);

    /**
     * 新增模型配置。
     *
     * @return 新建记录 VO
     */
    ModelItemVO createModel(Map<String, Object> body);

    /**
     * 更新模型配置。
     */
    void updateModel(Map<String, Object> body);

    /**
     * 软删模型配置。
     */
    void deleteModel(Map<String, Object> body);

    /**
     * 排障用系统信息（无 cost）。
     */
    Map<String, Object> systemInfo();

    /**
     * 审计日志分页查询（配合 PageHelper）。
     */
    List<AuditLogItemVO> listAuditLogs(String action, String targetType, String status);
}

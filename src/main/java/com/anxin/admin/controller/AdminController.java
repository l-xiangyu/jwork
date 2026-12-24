package com.anxin.admin.controller;

import com.anxin.admin.domain.vo.AuditLogItemVO;
import com.anxin.admin.domain.vo.ModelItemVO;
import com.anxin.admin.service.IAdminService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.entity.TableDataInfo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理后台：模型配置 / 系统信息 / 审计日志。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController extends BaseController {

    private final IAdminService adminService;

    public AdminController(IAdminService adminService) {
        this.adminService = adminService;
    }

    /**
     * 模型列表。
     *
     * @param status 可选 active/inactive
     */
    @GetMapping("/models")
    public AjaxResult<List<ModelItemVO>> models(
            @RequestParam(value = "status", required = false) String status) {
        return success(adminService.listModels(status));
    }

    /**
     * 新增模型配置。
     */
    @PostMapping("/models")
    public AjaxResult<ModelItemVO> createModel(@RequestBody Map<String, Object> body) {
        return success(adminService.createModel(body));
    }

    /**
     * 更新模型配置。
     */
    @PostMapping("/models/update")
    public AjaxResult<Void> updateModel(@RequestBody Map<String, Object> body) {
        adminService.updateModel(body);
        return success();
    }

    /**
     * 软删模型配置。
     */
    @PostMapping("/models/delete")
    public AjaxResult<Void> deleteModel(@RequestBody Map<String, Object> body) {
        adminService.deleteModel(body);
        return success();
    }

    /**
     * 排障用系统信息（无 cost）。
     */
    @GetMapping("/system-info")
    public AjaxResult<Map<String, Object>> systemInfo() {
        return success(adminService.systemInfo());
    }

    /**
     * 审计日志分页。
     */
    @GetMapping("/audit-log")
    public TableDataInfo auditLog(
            @RequestParam(value = "action", required = false) String action,
            @RequestParam(value = "targetType", required = false) String targetType,
            @RequestParam(value = "status", required = false) String status) {
        startPage();
        List<AuditLogItemVO> list = adminService.listAuditLogs(action, targetType, status);
        return getDataTable(list);
    }
}

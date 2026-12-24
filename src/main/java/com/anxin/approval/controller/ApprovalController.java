package com.anxin.approval.controller;

import com.anxin.approval.domain.ApprovalLog;
import com.anxin.approval.service.IApprovalService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 审批 HTTP 接口。
 * <p>
 * 路径与前端约定：{@code POST /api/approve}、{@code GET /api/approval/history}。
 * 高危工具的 register / getStatus 不走 HTTP，由引擎直接调 {@link IApprovalService}。
 */
@RestController
public class ApprovalController extends BaseController {

    private final IApprovalService approvalService;

    /**
     * 构造注入审批服务。
     *
     * @param approvalService 审批服务
     */
    public ApprovalController(IApprovalService approvalService) {
        this.approvalService = approvalService;
    }

    /**
     * 提交审批结果。
     * <p>
     * body 字段：
     * <ul>
     *   <li>{@code requestId} — 审批请求 ID</li>
     *   <li>{@code approved} — 字符串 {@code "true"} / {@code "false"}（与前端一致）</li>
     * </ul>
     *
     * @param body 请求体
     * @return 统一 {@link AjaxResult}，成功无 data
     */
    @PostMapping("/api/approve")
    public AjaxResult approve(@RequestBody Map<String, Object> body) {
        // 从 body 取出字符串形式参数（兼容 JSON 数字等被 toString 的情况）
        String requestId = body.get("requestId") == null ? null : String.valueOf(body.get("requestId"));
        String approvedStr = body.get("approved") == null ? null : String.valueOf(body.get("approved"));
        if (requestId == null || requestId.isBlank() || approvedStr == null || approvedStr.isBlank()) {
            throw new ServiceException(400, "缺少参数 requestId 或 approved");
        }
        // 接口约定只认字符串 true/false，不接受布尔或 1/0
        if (!"true".equals(approvedStr) && !"false".equals(approvedStr)) {
            throw new ServiceException(400, "approved 仅支持 \"true\" 或 \"false\"");
        }
        approvalService.submitApproval(requestId, "true".equals(approvedStr));
        return success();
    }

    /**
     * 查询审批历史（最近 50 条，按 id 倒序）。
     *
     * @return {@code AjaxResult.data} 为 {@link ApprovalLog} 列表
     */
    @GetMapping("/api/approval/history")
    public AjaxResult history() {
        List<ApprovalLog> list = approvalService.listHistory(50);
        return success(list);
    }
}

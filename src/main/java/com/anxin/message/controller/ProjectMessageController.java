package com.anxin.message.controller;

import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.message.service.IProjectMessageService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 项目消息 HTTP 接口
 * <p>
 * 路径参数 {@code projectId} 为业务项目 ID。
 */
@RestController
public class ProjectMessageController extends BaseController {

    private final IProjectMessageService projectMessageService;

    public ProjectMessageController(IProjectMessageService projectMessageService) {
        this.projectMessageService = projectMessageService;
    }

    /**
     * 项目历史消息分页。
     * <p>
     * body：{@code limit?}、{@code order?}、{@code page_token?}
     */
    @PostMapping("/api/projects/{projectId}/messages")
    public AjaxResult queryMessages(@PathVariable("projectId") String projectId,
                                    @RequestBody(required = false) Map<String, Object> body) {
        int limit = asInt(body, "limit", 100);
        String order = asString(body, "order");
        String pageToken = asString(body, "page_token");
        Map<String, Object> data = projectMessageService.queryMessages(projectId, pageToken, limit, order);
        return success(data);
    }

    /**
     * 检查是否可撤回。
     * <p>
     * body：{@code target_message_id}
     */
    @PostMapping("/api/projects/{projectId}/checkpoints/rollback/check")
    public AjaxResult checkRollback(@PathVariable("projectId") String projectId,
                                    @RequestBody Map<String, Object> body) {
        String targetMessageId = requireTargetMessageId(body);
        return success(projectMessageService.checkRollback(projectId, targetMessageId));
    }

    /**
     * 执行撤回。
     * <p>
     * body：{@code target_message_id}
     */
    @PostMapping("/api/projects/{projectId}/checkpoints/rollback/start")
    public AjaxResult startRollback(@PathVariable("projectId") String projectId,
                                    @RequestBody Map<String, Object> body) {
        String targetMessageId = requireTargetMessageId(body);
        return success(projectMessageService.startRollback(projectId, targetMessageId));
    }

    /**
     * 取消撤回。
     */
    @PostMapping("/api/projects/{projectId}/checkpoints/rollback/undo")
    public AjaxResult undoRollback(@PathVariable("projectId") String projectId,
                                   @RequestBody(required = false) Map<String, Object> body) {
        return success(projectMessageService.undoRollback(projectId));
    }

    private static String requireTargetMessageId(Map<String, Object> body) {
        if (body == null) {
            throw new ServiceException(400, "缺少 target_message_id");
        }
        String id = asString(body, "target_message_id");
        if (id == null || id.isBlank()) {
            id = asString(body, "targetMessageId");
        }
        if (id == null || id.isBlank()) {
            throw new ServiceException(400, "缺少 target_message_id");
        }
        return id;
    }

    private static String asString(Map<String, Object> body, String key) {
        if (body == null || body.get(key) == null) {
            return null;
        }
        return String.valueOf(body.get(key));
    }

    private static int asInt(Map<String, Object> body, String key, int defaultValue) {
        if (body == null || body.get(key) == null) {
            return defaultValue;
        }
        Object raw = body.get(key);
        if (raw instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}

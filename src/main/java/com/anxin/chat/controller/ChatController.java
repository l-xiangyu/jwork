package com.anxin.chat.controller;

import com.anxin.chat.service.IChatService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * 聊天 HTTP：SSE 对话、中断、ask_user 回答。
 * <p>
 * 无话题（D20）：中断仅 {@code project_id}，不处理 {@code topic_id}。
 */
@RestController
public class ChatController extends BaseController {

    private final IChatService chatService;

    /**
     * @param chatService 聊天编排服务
     */
    public ChatController(IChatService chatService) {
        this.chatService = chatService;
    }

    /**
     * 主聊天 SSE。
     * <p>
     * body：{@code message}、{@code project_id} 必填；{@code skill?}、{@code model?}、{@code history?}。
     */
    @PostMapping(value = "/api/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@RequestBody Map<String, Object> body) {
        return chatService.chat(body);
    }

    /**
     * 中断当前项目 AI 生成。
     * <p>
     * body：仅 {@code project_id}（忽略 topic_id）。
     */
    @PostMapping("/api/chat/interrupt")
    public AjaxResult interrupt(@RequestBody Map<String, Object> body) {
        String projectId = requireProjectId(body);
        chatService.interrupt(projectId);
        return success();
    }

    /**
     * ask_user 用户提交回答。
     * <p>
     * body：{@code askId}、{@code answer}。
     */
    @PostMapping("/api/answer")
    public AjaxResult answer(@RequestBody Map<String, Object> body) {
        if (body == null) {
            throw new ServiceException(400, "缺少请求体");
        }
        String askId = firstNonBlank(asString(body.get("askId")), asString(body.get("ask_id")));
        String answer = asString(body.get("answer"));
        if (askId == null || askId.isBlank()) {
            throw new ServiceException(400, "askId 不能为空");
        }
        boolean ok = chatService.answer(askId, answer != null ? answer : "");
        if (!ok) {
            throw new ServiceException(400, "askId 无效或已失效");
        }
        return success();
    }

    private static String requireProjectId(Map<String, Object> body) {
        if (body == null) {
            throw new ServiceException(400, "缺少请求体");
        }
        String projectId = firstNonBlank(asString(body.get("project_id")), asString(body.get("projectId")));
        if (projectId == null || projectId.isBlank()) {
            throw new ServiceException(400, "project_id 不能为空");
        }
        return projectId.trim();
    }

    private static String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a;
        }
        if (b != null && !b.isBlank()) {
            return b;
        }
        return null;
    }
}

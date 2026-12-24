package com.anxin.chat.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * 聊天编排：SSE 对话、中断、ask_user 回答。
 */
public interface IChatService {

    /**
     * 启动一轮对话（SSE）。
     * <p>
     * 必填：{@code message}、{@code project_id}；可选 {@code skill}（员工 code）、{@code model}、
     * {@code history}、{@code mentions}、{@code mcp_servers}、{@code internet_search}。
     * {@code mentions}/{@code mcp_servers} 由本服务解析并传入引擎。
     * {@code internet_search} 为 true 时本轮挂载 {@code web_search}。
     *
     * @param body 请求体
     * @return SSE emitter
     */
    SseEmitter chat(Map<String, Object> body);

    /**
     * 中断当前项目生成（仅 {@code project_id}）。
     *
     * @param projectId 业务项目 ID
     */
    void interrupt(String projectId);

    /**
     * 提交 ask_user 回答，唤醒引擎。
     *
     * @param askId  提问 ID
     * @param answer 用户回答
     * @return true 若成功唤醒
     */
    boolean answer(String askId, String answer);
}

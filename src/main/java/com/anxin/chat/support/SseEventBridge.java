package com.anxin.chat.support;

import com.anxin.agent.context.EngineEventListener;
import com.anxin.common.utils.LogUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/**
 * 将引擎 {@link EngineEventListener} 事件桥接到 SSE；可选旁路落库回调。
 */
public final class SseEventBridge implements EngineEventListener {

    private final SseEmitter emitter;
    private final ObjectMapper objectMapper;
    private final BiConsumer<String, Object> onEventSideEffect;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    /**
     * @param emitter           SSE 连接
     * @param objectMapper      JSON 序列化
     * @param onEventSideEffect 旁路（如消息落库），可为 null
     */
    public SseEventBridge(SseEmitter emitter,
                          ObjectMapper objectMapper,
                          BiConsumer<String, Object> onEventSideEffect) {
        this.emitter = emitter;
        this.objectMapper = objectMapper;
        this.onEventSideEffect = onEventSideEffect;
    }

    @Override
    public void onEvent(String event, Object data) {
        if (closed.get()) {
            return;
        }
        if (onEventSideEffect != null) {
            try {
                onEventSideEffect.accept(event, data);
            } catch (Exception e) {
                LogUtils.warn("[chat] 事件旁路处理失败 event={}: {}", event, e.getMessage());
            }
        }
        try {
            Object payload = data != null ? data : Map.of();
            String json = objectMapper.writeValueAsString(payload);
            // 规格与前端约定：event: xxx / data: {...}（冒号后空格）
            emitter.send(SseEmitter.event()
                    .name(" " + event)
                    .data(" " + json));
        } catch (IOException e) {
            closed.set(true);
            LogUtils.warn("[chat] SSE 发送失败 event={}: {}", event, e.getMessage());
            try {
                emitter.completeWithError(e);
            } catch (Exception ignored) {
                // 连接已断
            }
        } catch (Exception e) {
            LogUtils.warn("[chat] SSE 序列化失败 event={}: {}", event, e.getMessage());
        }
    }

    /** 标记桥接已关闭，后续事件不再推送。 */
    public void markClosed() {
        closed.set(true);
    }

    /** 是否已关闭。 */
    public boolean isClosed() {
        return closed.get();
    }
}

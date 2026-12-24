package com.anxin.agent.support.stage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * 平台阶段进度（非 ReAct 工具）：如文档识别 / OCR。
 * 通过 ThreadLocal 挂到当前聊天线程，供抽取层上报。
 */
public final class StageProgress {

    public static final String EVENT = "stage";
    public static final String NAME_DOCUMENT_RECOGNITION = "document_recognition";

    private static final ThreadLocal<BiConsumer<String, Map<String, Object>>> HOLDER = new ThreadLocal<>();

    private StageProgress() {
    }

    public static void bind(BiConsumer<String, Map<String, Object>> emitter) {
        HOLDER.set(emitter);
    }

    public static void unbind() {
        HOLDER.remove();
    }

    public static boolean isBound() {
        return HOLDER.get() != null;
    }

    /**
     * @param name    阶段名，如 document_recognition
     * @param status  running / done / error
     * @param message 用户可见文案
     * @param current 当前步进（可空）
     * @param total   总步进（可空）
     * @param file    当前文件名（可空）
     */
    public static void emit(String name,
                            String status,
                            String message,
                            Integer current,
                            Integer total,
                            String file) {
        BiConsumer<String, Map<String, Object>> emitter = HOLDER.get();
        if (emitter == null) {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", name != null ? name : "stage");
        payload.put("status", status != null ? status : "running");
        if (message != null) {
            payload.put("message", message);
        }
        if (current != null) {
            payload.put("current", current);
        }
        if (total != null) {
            payload.put("total", total);
        }
        if (file != null && !file.isBlank()) {
            payload.put("file", file);
        }
        try {
            emitter.accept(EVENT, payload);
        } catch (Exception ignored) {
            // 进度失败不影响主流程
        }
    }

    public static void documentRecognition(String status,
                                           String message,
                                           Integer current,
                                           Integer total,
                                           String file) {
        emit(NAME_DOCUMENT_RECOGNITION, status, message, current, total, file);
    }
}

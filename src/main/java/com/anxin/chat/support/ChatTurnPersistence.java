package com.anxin.chat.support;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.message.service.IProjectMessageService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 单轮聊天流式落库。
 * <p>
 * 时间线：user → 思考段(reasoning) → 人话(narration) → 工具… → （可多轮）→ 最终答复(仅 done/error)。
 * <ul>
 *   <li>中途 {@code content} 落成短人话进度；仅当正文过长/像 HTML 且本步调工具时丢弃（避免写文件前倒全文）</li>
 *   <li>每步思考独立一行（thinking / thinking_done），不跨步覆盖</li>
 *   <li>{@code tool_preparing} 可提前判定丢弃超长人话；{@code tool_args} 不落库；正式调用仍等 tool_call</li>
 * </ul>
 */
public final class ChatTurnPersistence {

    /** payload.kind：思考段（仅 UI，回灌 LLM 时由 ChatHistoryAssembler 跳过） */
    public static final String PAYLOAD_KIND_REASONING = "reasoning";
    /** payload.kind：人话进度（中途 content，非正式终答） */
    public static final String PAYLOAD_KIND_NARRATION = "narration";
    /** 超长人话阈值：超过则视为「复述/倒正文」而非一两句进度 */
    private static final int BULKY_NARRATION_CHARS = 800;

    private final IProjectMessageService messageService;
    private final String projectId;
    private final String turnId;
    private final String userMessageId;
    /** 最终答复行预分配 id；真正 append 可能延后到 done */
    private final String answerMessageId;
    private final String skill;
    private final String model;

    /** 当前打开的思考段消息 id；null 表示没有进行中的思考行 */
    private String currentReasoningId;
    /** 当前思考段累计正文 */
    private String currentReasoningText = "";
    /** 当前打开的人话进度消息 id */
    private String currentNarrationId;
    /** 当前人话进度累计正文 */
    private String currentNarrationText = "";
    /** 最终答复行是否已 append */
    private boolean answerRowCreated;
    /** 最终答复正文（done/error 写入） */
    private String answerContent = "";
    private String status = "running";
    /** 上次 upsert 时间，用于节流 */
    private long lastUpsertAt;
    /** 思考内容有变更、待刷盘 */
    private boolean reasoningDirty;
    /** 人话内容有变更、待刷盘 */
    private boolean narrationDirty;
    /**
     * 本步已丢弃超长人话：后续 content 增量（常为 HTML 续写）不再落可见 narration。
     * 下一步 thinking 或终局时清零。
     */
    private boolean suppressBulkyNarrationRest;

    public ChatTurnPersistence(IProjectMessageService messageService,
                               String projectId,
                               String turnId,
                               String userMessageId,
                               String answerMessageId,
                               String skill,
                               String model) {
        this.messageService = messageService;
        this.projectId = projectId;
        this.turnId = turnId;
        this.userMessageId = userMessageId;
        this.answerMessageId = answerMessageId;
        this.skill = skill;
        this.model = model;
    }

    public static ChatTurnPersistence start(IProjectMessageService messageService,
                                            String projectId,
                                            String userText,
                                            String skill,
                                            String model,
                                            List<Map<String, Object>> attachments) {
        String turnId = UUID.randomUUID().toString();
        String userId = UUID.randomUUID().toString();
        String answerId = UUID.randomUUID().toString();
        ChatTurnPersistence p = new ChatTurnPersistence(
                messageService, projectId, turnId, userId, answerId, skill, model);
        p.begin(userText, attachments);
        return p;
    }

    public static ChatTurnPersistence start(IProjectMessageService messageService,
                                            String projectId,
                                            String userText,
                                            String skill,
                                            String model) {
        return start(messageService, projectId, userText, skill, model, null);
    }

    public void begin(String userText, List<Map<String, Object>> attachments) {
        Map<String, Object> userRow = new LinkedHashMap<>();
        userRow.put("id", userMessageId);
        userRow.put("role", "user");
        userRow.put("content", userText != null ? userText : "");
        userRow.put("status", "finished");
        userRow.put("turn_id", turnId);
        Map<String, Object> userPayload = basePayload();
        if (attachments != null && !attachments.isEmpty()) {
            userPayload.put("attachments", attachments);
        }
        if (!userPayload.isEmpty()) {
            userRow.put("payload", userPayload);
        }
        messageService.appendMessage(projectId, userRow);
        lastUpsertAt = System.currentTimeMillis();
    }

    public void begin(String userText, String skill, String model) {
        begin(userText, null);
    }

    public void begin(String userText, String skill, String model,
                      List<Map<String, Object>> attachments) {
        begin(userText, attachments);
    }

    /**
     * 消费引擎 SSE 事件并落库。
     * <p>
     * 关注的事件：thinking / thinking_done / content|narration / tool_call / tool_result /
     * user_input_required / done / error / aborted。
     * 忽略 tool_preparing、tool_args（纯前端预览，参数齐了再以 tool_call 落库）。
     *
     * @param event 事件名
     * @param data  事件载荷（通常为 Map）
     */
    @SuppressWarnings("unchecked")
    public void onEngineEvent(String event, Object data) {
        if (event == null) {
            return;
        }
        Map<String, Object> map = data instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        switch (event) {
            case "thinking" -> {
                suppressBulkyNarrationRest = false;
                Object c = map.get("content");
                if (c == null) {
                    return;
                }
                finishCurrentNarration(); // 思考与人话互斥收口；上一段短人话保留为 finished
                currentReasoningText = String.valueOf(c);
                ensureReasoningRow();
                upsertReasoningThrottled();
            }
            case "thinking_done" -> {
                Object c = map.get("content");
                if (c != null && !String.valueOf(c).isBlank()) {
                    currentReasoningText = String.valueOf(c).trim();
                }
                finishCurrentReasoning();
            }
            case "content", "narration" -> {
                // 短人话进度要展示；仅在本步已判定超长复述后忽略续写
                if (suppressBulkyNarrationRest) {
                    return;
                }
                Object c = map.get("content");
                if (c == null) {
                    return;
                }
                finishCurrentReasoning();
                currentNarrationText = String.valueOf(c);
                ensureNarrationRow();
                upsertNarrationThrottled();
            }
            case "tool_preparing" -> {
                finishCurrentReasoning();
                settleNarrationBeforeTool();
            }
            case "tool_call" -> {
                finishCurrentReasoning();
                settleNarrationBeforeTool();
                appendToolRow(map, false);
            }
            case "tool_result" -> appendToolRow(map, true);
            case "user_input_required" -> {
                finishCurrentReasoning();
                finishCurrentNarration();
                suppressBulkyNarrationRest = false;
                status = "suspended";
                Map<String, Object> payloadExtra = new LinkedHashMap<>();
                if (map.get("askId") != null) {
                    payloadExtra.put("askId", map.get("askId"));
                }
                if (map.get("question") != null) {
                    payloadExtra.put("question", map.get("question"));
                }
                if (map.get("options") != null) {
                    payloadExtra.put("options", map.get("options"));
                }
                if (map.get("multi") != null) {
                    payloadExtra.put("multi", map.get("multi"));
                }
                ensureAnswerRow();
                upsertAnswer(payloadExtra);
            }
            case "done" -> {
                Object c = map.get("content");
                if (c != null) {
                    answerContent = String.valueOf(c);
                }
                if ((answerContent == null || answerContent.isBlank())
                        && currentNarrationText != null
                        && !currentNarrationText.isBlank()
                        && !isBulkyNarration(currentNarrationText)) {
                    answerContent = currentNarrationText;
                }
                finishCurrentReasoning();
                suppressBulkyNarrationRest = false;
                status = "finished";
                if (currentNarrationId != null
                        && answerContent != null
                        && !answerContent.isBlank()
                        && answerContent.equals(currentNarrationText)) {
                    finalizeOpenNarrationAsAnswer();
                } else {
                    finishCurrentNarration(); // 短进度保留；正式答复另起一行
                    ensureAnswerRow();
                    upsertAnswer(null);
                }
            }
            case "error" -> {
                finishCurrentReasoning();
                finishCurrentNarration();
                suppressBulkyNarrationRest = false;
                status = "error";
                Object msg = map.get("message");
                if (msg != null && (answerContent == null || answerContent.isBlank())) {
                    answerContent = String.valueOf(msg);
                }
                ensureAnswerRow();
                upsertAnswer(null);
            }
            case "aborted" -> {
                finishCurrentReasoning();
                finishCurrentNarration();
                suppressBulkyNarrationRest = false;
                status = "aborted";
                if (answerRowCreated || (answerContent != null && !answerContent.isBlank())) {
                    ensureAnswerRow();
                    upsertAnswer(null);
                }
            }
            default -> {
                // step / tool_args / history 等：不改消息主行
            }
        }
    }

    /**
     * 工具到来时收口人话：短进度保留；超长/HTML 复述丢弃。
     */
    private void settleNarrationBeforeTool() {
        if (isBulkyNarration(currentNarrationText)) {
            discardPendingNarration();
            suppressBulkyNarrationRest = true;
        } else {
            finishCurrentNarration();
        }
    }

    /** 是否为「倒全文」级人话（非一两句进度） */
    private static boolean isBulkyNarration(String text) {
        if (text == null) {
            return false;
        }
        String s = text.trim();
        if (s.isEmpty()) {
            return false;
        }
        if (s.length() >= BULKY_NARRATION_CHARS) {
            return true;
        }
        String lower = s.toLowerCase();
        return lower.contains("<!doctype html") || lower.contains("<html");
    }

    /**
     * 丢弃本步超长人话；若已落库则标 suppressed，避免刷新后复述。
     */
    private void discardPendingNarration() {
        if (currentNarrationId != null) {
            try {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", currentNarrationId);
                row.put("role", "assistant");
                row.put("content", "");
                row.put("reasoning_content", "");
                row.put("status", "finished");
                row.put("turn_id", turnId);
                Map<String, Object> payload = basePayload();
                payload.put("kind", "narration_suppressed");
                row.put("payload", payload);
                messageService.upsertMessage(projectId, row);
            } catch (Exception e) {
                LogUtils.warn("[chat] discard narration 失败: {}", e.getMessage());
            }
        }
        currentNarrationId = null;
        currentNarrationText = "";
        narrationDirty = false;
    }

    /**
     * 若尚无打开的思考行则 append 一条 running 的 reasoning 消息。
     */
    private void ensureReasoningRow() {
        if (currentReasoningId != null) {
            return;
        }
        currentReasoningId = UUID.randomUUID().toString();
        try {
            Map<String, Object> row = newReasoningRow(currentReasoningId, "running");
            messageService.appendMessage(projectId, row);
            lastUpsertAt = System.currentTimeMillis();
            reasoningDirty = false;
        } catch (Exception e) {
            LogUtils.warn("[chat] append reasoning 失败: {}", e.getMessage());
            currentReasoningId = null;
        }
    }

    /**
     * 关闭当前思考段：刷脏数据后标记 finished，并清空 current*。
     */
    private void finishCurrentReasoning() {
        if (currentReasoningId == null) {
            return;
        }
        if (reasoningDirty) {
            upsertOpenReasoning();
        }
        try {
            Map<String, Object> row = newReasoningRow(currentReasoningId, "finished");
            messageService.upsertMessage(projectId, row);
        } catch (Exception e) {
            LogUtils.warn("[chat] finish reasoning 失败: {}", e.getMessage());
        }
        currentReasoningId = null;
        currentReasoningText = "";
        reasoningDirty = false;
        lastUpsertAt = System.currentTimeMillis();
    }

    /**
     * 若尚无打开的人话行则 append 一条 running 的 narration 消息。
     */
    private void ensureNarrationRow() {
        if (currentNarrationId != null) {
            return;
        }
        currentNarrationId = UUID.randomUUID().toString();
        try {
            Map<String, Object> row = newNarrationRow(currentNarrationId, "running");
            messageService.appendMessage(projectId, row);
            lastUpsertAt = System.currentTimeMillis();
            narrationDirty = false;
        } catch (Exception e) {
            LogUtils.warn("[chat] append narration 失败: {}", e.getMessage());
            currentNarrationId = null;
        }
    }

    /**
     * 关闭当前人话进度段：刷脏数据后标记 finished。
     */
    private void finishCurrentNarration() {
        if (currentNarrationId == null) {
            return;
        }
        if (narrationDirty) {
            upsertOpenNarration();
        }
        try {
            Map<String, Object> row = newNarrationRow(currentNarrationId, "finished");
            messageService.upsertMessage(projectId, row);
        } catch (Exception e) {
            LogUtils.warn("[chat] finish narration 失败: {}", e.getMessage());
        }
        currentNarrationId = null;
        currentNarrationText = "";
        narrationDirty = false;
        lastUpsertAt = System.currentTimeMillis();
    }

    /**
     * 终局人话与最终答复全文相同：去掉 narration 标记，原地升为正式答复行，避免重复两条。
     */
    private void finalizeOpenNarrationAsAnswer() {
        if (currentNarrationId == null) {
            return;
        }
        try {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", currentNarrationId);
            row.put("role", "assistant");
            row.put("content", answerContent != null ? answerContent : "");
            row.put("reasoning_content", "");
            row.put("status", "finished");
            row.put("turn_id", turnId);
            Map<String, Object> payload = basePayload();
            if (!payload.isEmpty()) {
                row.put("payload", payload);
            }
            messageService.upsertMessage(projectId, row);
            answerRowCreated = true;
        } catch (Exception e) {
            LogUtils.warn("[chat] finalize narration as answer 失败: {}", e.getMessage());
            finishCurrentNarration();
            ensureAnswerRow();
            upsertAnswer(null);
            return;
        }
        currentNarrationId = null;
        currentNarrationText = "";
        narrationDirty = false;
        lastUpsertAt = System.currentTimeMillis();
    }

    /**
     * 确保最终答复行已 append（尚未创建时才写库）。
     */
    private void ensureAnswerRow() {
        if (answerRowCreated) {
            return;
        }
        try {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", answerMessageId);
            row.put("role", "assistant");
            row.put("content", answerContent != null ? answerContent : "");
            row.put("reasoning_content", "");
            row.put("status", status != null ? status : "running");
            row.put("turn_id", turnId);
            Map<String, Object> payload = basePayload();
            if (!payload.isEmpty()) {
                row.put("payload", payload);
            }
            messageService.appendMessage(projectId, row);
            answerRowCreated = true;
            lastUpsertAt = System.currentTimeMillis();
        } catch (Exception e) {
            LogUtils.warn("[chat] append answer 失败: {}", e.getMessage());
        }
    }

    /** 标记思考脏数据；达到节流间隔则立即 upsert */
    private void upsertReasoningThrottled() {
        reasoningDirty = true;
        long now = System.currentTimeMillis();
        if (now - lastUpsertAt >= Config.CHAT_PERSIST_THROTTLE_MS) {
            upsertOpenReasoning();
            lastUpsertAt = now;
        }
    }

    /** 把当前打开的思考行刷成 running + 最新正文 */
    private void upsertOpenReasoning() {
        if (currentReasoningId == null) {
            return;
        }
        try {
            messageService.upsertMessage(projectId, newReasoningRow(currentReasoningId, "running"));
            reasoningDirty = false;
            lastUpsertAt = System.currentTimeMillis();
        } catch (Exception e) {
            LogUtils.warn("[chat] upsert reasoning 失败: {}", e.getMessage());
        }
    }

    /** 标记人话脏数据；达到节流间隔则立即 upsert */
    private void upsertNarrationThrottled() {
        narrationDirty = true;
        long now = System.currentTimeMillis();
        if (now - lastUpsertAt >= Config.CHAT_PERSIST_THROTTLE_MS) {
            upsertOpenNarration();
            lastUpsertAt = now;
        }
    }

    /** 把当前打开的人话行刷成 running + 最新正文 */
    private void upsertOpenNarration() {
        if (currentNarrationId == null) {
            return;
        }
        try {
            messageService.upsertMessage(projectId, newNarrationRow(currentNarrationId, "running"));
            narrationDirty = false;
            lastUpsertAt = System.currentTimeMillis();
        } catch (Exception e) {
            LogUtils.warn("[chat] upsert narration 失败: {}", e.getMessage());
        }
    }

    /** 更新已存在的最终答复行（正文 / status / ask 扩展字段） */
    private void upsertAnswer(Map<String, Object> payloadExtra) {
        if (!answerRowCreated) {
            return;
        }
        try {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", answerMessageId);
            row.put("role", "assistant");
            row.put("content", answerContent != null ? answerContent : "");
            row.put("reasoning_content", "");
            row.put("status", status);
            row.put("turn_id", turnId);
            Map<String, Object> payload = basePayload();
            if (payloadExtra != null && !payloadExtra.isEmpty()) {
                payload.putAll(payloadExtra);
            }
            if (!payload.isEmpty()) {
                row.put("payload", payload);
            }
            messageService.upsertMessage(projectId, row);
            lastUpsertAt = System.currentTimeMillis();
        } catch (Exception e) {
            LogUtils.warn("[chat] upsert answer 失败: {}", e.getMessage());
        }
    }

    /**
     * 构造思考段消息行。
     * content 留空；正文放 reasoning_content；payload.kind=reasoning 供 UI/回灌识别。
     *
     * @param id        消息 id
     * @param rowStatus running / finished
     */
    private Map<String, Object> newReasoningRow(String id, String rowStatus) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("role", "assistant");
        row.put("content", "");
        row.put("reasoning_content", currentReasoningText != null ? currentReasoningText : "");
        row.put("status", rowStatus);
        row.put("turn_id", turnId);
        Map<String, Object> payload = basePayload();
        payload.put("kind", PAYLOAD_KIND_REASONING);
        row.put("payload", payload);
        return row;
    }

    /**
     * 构造人话进度消息行。
     * 正文在 content；payload.kind=narration，回灌 LLM 时跳过。
     *
     * @param id        消息 id
     * @param rowStatus running / finished
     */
    private Map<String, Object> newNarrationRow(String id, String rowStatus) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("role", "assistant");
        row.put("content", currentNarrationText != null ? currentNarrationText : "");
        row.put("reasoning_content", "");
        row.put("status", rowStatus);
        row.put("turn_id", turnId);
        Map<String, Object> payload = basePayload();
        payload.put("kind", PAYLOAD_KIND_NARRATION);
        row.put("payload", payload);
        return row;
    }

    /**
     * 追加工具消息行。
     * <p>
     * 调用与结果各写一行：payload.tool = { name, callId, args?, result? }，
     * 前端 {@code normalizeToolShape} 再收成卡片 detail。
     *
     * @param map      引擎 tool_call / tool_result 事件字段
     * @param isResult true=结果行；false=调用行
     */
    private void appendToolRow(Map<String, Object> map, boolean isResult) {
        try {
            String callId = firstNonBlank(asString(map.get("id")), UUID.randomUUID().toString().replace("-", ""));
            String name = firstNonBlank(asString(map.get("name")), "tool");
            Map<String, Object> toolPayload = new LinkedHashMap<>();
            toolPayload.put("name", name);
            toolPayload.put("callId", callId);
            if (map.containsKey("arguments")) {
                toolPayload.put("args", map.get("arguments"));
            }
            if (isResult && map.containsKey("result")) {
                toolPayload.put("result", map.get("result"));
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", UUID.randomUUID().toString());
            row.put("role", "tool");
            row.put("content", isResult ? asString(map.get("result")) : "");
            row.put("status", isResult ? "finished" : "running");
            row.put("turn_id", turnId);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("tool", toolPayload);
            row.put("payload", payload);
            messageService.appendMessage(projectId, row);
        } catch (Exception e) {
            LogUtils.warn("[chat] append tool 失败: {}", e.getMessage());
        }
    }

    private Map<String, Object> basePayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        if (skill != null && !skill.isBlank()) {
            payload.put("skill", skill);
        }
        if (model != null && !model.isBlank()) {
            payload.put("model", model);
        }
        return payload;
    }

    private static String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a;
        }
        return b;
    }
}

package com.anxin.chat.support;

import com.anxin.agent.llm.ChatMessage;
import com.anxin.message.domain.vo.ProjectMessageVO;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【干什么用】
 * 把数据库里存的「项目消息列表」拼回大模型能看懂的多轮对话 history。
 *
 * 【为什么要有这个类】
 * 落库时：user / assistant / tool 是一行行拆开存的（tool 还拆成「调用行」+「结果行」）。
 * 调 LLM 时：必须是行业常见格式——
 *   assistant(带 tool_calls) → tool 结果 → … → assistant(最终文字)
 * 若只塞 user/assistant 文字、丢掉 tool，下一轮模型就看不到上次真实请求过的 URL，容易瞎猜接口地址。
 *
 * 【输入】{@link ProjectMessageVO} 列表，一般已按 seq 升序。
 * 【输出】{@link ChatMessage} 列表，交给 {@code AgentEngine} 当 history（不含 system）。
 */
public final class ChatHistoryAssembler {

    /**
     * 单条 tool 返回文本写进历史时的最大字符数。
     * 过长会占 token、涨费用；超长截断并标 ...(truncated)。
     */
    private static final int TOOL_RESULT_MAX_CHARS = 4000;

    /** Jackson：把 tool 参数 Map 编成 JSON 字符串，供 OpenAI 风格 arguments 字段使用 */
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    /** 工具类，禁止 new */
    private ChatHistoryAssembler() {
    }

    /**
     * 主入口：按顺序扫描落库消息，组装 LLM history。
     *
     * @param rows 按 seq 升序的项目消息；可为 null
     * @return 可直接塞进引擎的 history；空输入返回空列表（不是 null）
     */
    public static List<ChatMessage> assemble(List<ProjectMessageVO> rows) {
        // 最终交给引擎的历史列表
        List<ChatMessage> out = new ArrayList<>();
        // 没消息就直接返回，避免后面空指针
        if (rows == null || rows.isEmpty()) {
            return out;
        }

        // 用下标手动扫，方便「吃掉」后面连续的 tool 行
        int i = 0;
        while (i < rows.size()) {
            ProjectMessageVO vo = rows.get(i);
            // 空行或已撤回消息：跳过，不进模型上下文
            if (vo == null || isRevoked(vo)) {
                i++;
                continue;
            }
            // 统一成小写 role，后面好比较
            String role = roleOf(vo);

            // ---------- 用户说的话：原样进 history ----------
            if ("user".equals(role)) {
                out.add(ChatMessage.user(textOf(vo)));
                i++;
                continue;
            }

            // ---------- 助手消息 + 同轮后面的 tool 们 ----------
            // 落库形状通常是：assistant(最终正文) → tool调用 → tool结果 → …
            // 或新时间线：assistant(kind=reasoning) → tool… → assistant(答复)
            // LLM 需要的形状是：assistant(tool_calls) → tool结果… → assistant(最终正文)
            if ("assistant".equals(role)) {
                // UI 思考段不进模型上下文；其后 tool 行走孤儿 tool 分支组装
                if (isReasoningSegment(vo)) {
                    i++;
                    continue;
                }
                // 同一轮的 turn_id，用来判断后面 tool 是否属于这一轮
                String turnId = vo.getTurnId();
                // 助手最终给用户看的文字（预览、答复等）
                String assistantText = textOf(vo);
                // 思考过程（若有），挂在最终 assistant 上
                String reasoning = vo.getReasoningContent();
                // 先消费掉这一行 assistant，指针移到后面
                i++;
                // 收集本轮成对的「调用 + 结果」
                List<ToolPair> pairs = new ArrayList<>();
                while (i < rows.size()) {
                    ProjectMessageVO next = rows.get(i);
                    if (next == null || isRevoked(next)) {
                        i++;
                        continue;
                    }
                    // 跳过夹在中间的思考段，继续收 tool
                    if ("assistant".equals(roleOf(next)) && isReasoningSegment(next)) {
                        i++;
                        continue;
                    }
                    // 不是 tool 了：说明本轮工具段结束
                    if (!"tool".equals(roleOf(next))) {
                        break;
                    }
                    // turn_id 变了：属于下一轮，别吞进来
                    if (turnId != null && !turnId.isBlank()
                            && next.getTurnId() != null && !next.getTurnId().isBlank()
                            && !turnId.equals(next.getTurnId())) {
                        break;
                    }
                    // 把这一行 tool 合并进 pairs（调用行补 args，结果行补 result）
                    ingestToolRow(pairs, next);
                    i++;
                }
                // 先输出：assistant(tool_calls) + 各 tool 结果（模型才能看见 url 等参数）
                emitToolPairs(out, pairs);
                // 再输出：最终助手正文（有内容才加，避免空壳）
                if (assistantText != null && !assistantText.isBlank()) {
                    ChatMessage finalAs = ChatMessage.assistant(assistantText);
                    if (reasoning != null && !reasoning.isBlank()) {
                        finalAs.setReasoningContent(reasoning);
                    }
                    out.add(finalAs);
                }
                continue;
            }

            // ---------- 没有前置 assistant 的孤儿 tool（少见，兜底） ----------
            if ("tool".equals(role)) {
                List<ToolPair> pairs = new ArrayList<>();
                String turnId = vo.getTurnId();
                while (i < rows.size()) {
                    ProjectMessageVO next = rows.get(i);
                    if (next == null || isRevoked(next) || !"tool".equals(roleOf(next))) {
                        break;
                    }
                    if (turnId != null && !turnId.isBlank()
                            && next.getTurnId() != null && !next.getTurnId().isBlank()
                            && !turnId.equals(next.getTurnId())) {
                        break;
                    }
                    ingestToolRow(pairs, next);
                    i++;
                }
                emitToolPairs(out, pairs);
                continue;
            }

            // 其它未知 role：跳过，避免脏数据卡死循环
            i++;
        }
        return out;
    }

    /**
     * 把已拼好的 ToolPair 列表写成 LLM 格式：
     * 1) 一条 assistant，挂上全部 tool_calls；
     * 2) 每条调用对应一条 role=tool 的结果消息。
     */
    private static void emitToolPairs(List<ChatMessage> out, List<ToolPair> pairs) {
        if (pairs == null || pairs.isEmpty()) {
            return;
        }
        // 抽出所有有效的 ToolCall 定义
        List<ChatMessage.ToolCall> calls = new ArrayList<>();
        for (ToolPair p : pairs) {
            if (p.call != null) {
                calls.add(p.call);
            }
        }
        // 一个 call 都没有就别造空 assistant
        if (calls.isEmpty()) {
            return;
        }
        // content=null：这一条只负责声明「我要调哪些工具」，正文在后面的 final assistant
        ChatMessage withCalls = ChatMessage.assistant(null);
        withCalls.setToolCalls(calls);
        out.add(withCalls);
        // 按同一顺序追加 tool 结果，tool_call_id 必须对得上
        for (ToolPair p : pairs) {
            if (p.call == null) {
                continue;
            }
            out.add(ChatMessage.toolResult(
                    p.call.getId(),
                    p.call.getName(),
                    // 结果可能很长，截断控 token
                    truncate(p.resultText != null ? p.resultText : "")));
        }
    }

    /**
     * 吃进一行落库的 tool 消息，合并进 pairs。
     * 落库习惯：同一 callId 先有「带 args 的调用行」，再有「带 result 的结果行」。
     */
    private static void ingestToolRow(List<ToolPair> pairs, ProjectMessageVO vo) {
        // payload.tool 里才有 name / callId / args / result
        Map<String, Object> tool = toolMap(vo);
        // 优先用业务 callId，没有再退回消息 id
        String callId = firstNonBlank(str(tool.get("callId")), str(tool.get("id")), vo.getId());
        String name = firstNonBlank(str(tool.get("name")), "tool");
        // 参数字段名兼容 args / arguments
        Object argsObj = tool.get("args");
        if (argsObj == null) {
            argsObj = tool.get("arguments");
        }
        boolean hasArgs = argsObj != null;
        // 有 result 字段，或 content 非空，都当作「结果行」
        boolean hasResult = tool.containsKey("result")
                || (vo.getContent() != null && !vo.getContent().isBlank());

        // 同一 callId 合并到同一个 ToolPair
        ToolPair pair = findPair(pairs, callId);
        if (pair == null) {
            pair = new ToolPair(callId);
            pairs.add(pair);
        }
        // 调用行：补全 ToolCall（含 argumentsJson，模型下轮能看见 url）
        if (hasArgs && pair.call == null) {
            ChatMessage.ToolCall tc = new ChatMessage.ToolCall();
            tc.setId(callId);
            tc.setName(name);
            tc.setArguments(asArgsMap(argsObj));
            tc.setArgumentsJson(toJson(argsObj));
            pair.call = tc;
        }
        // 结果行：记下返回文本；若只有结果没有调用定义，造一个空参数的 call 占位
        if (hasResult) {
            String fromPayload = str(tool.get("result"));
            pair.resultText = fromPayload != null && !fromPayload.isBlank()
                    ? fromPayload
                    : textOf(vo);
            if (pair.call == null) {
                ChatMessage.ToolCall tc = new ChatMessage.ToolCall();
                tc.setId(callId);
                tc.setName(name);
                tc.setArguments(Map.of());
                tc.setArgumentsJson("{}");
                pair.call = tc;
            }
        }
    }

    /** 在已收集的 pairs 里按 callId 找同一条工具调用 */
    private static ToolPair findPair(List<ToolPair> pairs, String callId) {
        for (ToolPair p : pairs) {
            if (callId != null && callId.equals(p.callId)) {
                return p;
            }
        }
        return null;
    }

    /**
     * 从 VO.payload 取出 tool 子对象。
     * 落库结构大致：{ "tool": { "name", "callId", "args", "result" } }
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> toolMap(ProjectMessageVO vo) {
        Map<String, Object> payload = vo.getPayload();
        if (payload == null) {
            return Map.of();
        }
        Object tool = payload.get("tool");
        if (tool instanceof Map<?, ?> m) {
            return (Map<String, Object>) m;
        }
        return Map.of();
    }

    /** 把 args 转成 Map，供引擎内部使用；字符串则尝试 JSON 反序列化 */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> asArgsMap(Object argsObj) {
        if (argsObj instanceof Map<?, ?> m) {
            return new LinkedHashMap<>((Map<String, Object>) m);
        }
        if (argsObj instanceof String s && !s.isBlank()) {
            try {
                Map<?, ?> parsed = JSON.readValue(s, Map.class);
                if (parsed != null) {
                    return new LinkedHashMap<>((Map<String, Object>) parsed);
                }
            } catch (Exception ignored) {
                // 解析失败就当空参数，不中断整段历史组装
            }
        }
        return new LinkedHashMap<>();
    }

    /** 把 args 编成 JSON 字符串，写入 ToolCall.argumentsJson（协议层需要） */
    private static String toJson(Object argsObj) {
        if (argsObj == null) {
            return "{}";
        }
        if (argsObj instanceof String s) {
            return s.isBlank() ? "{}" : s;
        }
        try {
            return JSON.writeValueAsString(argsObj);
        } catch (Exception e) {
            return "{}";
        }
    }

    /** 撤回消息不进上下文 */
    private static boolean isRevoked(ProjectMessageVO vo) {
        return vo.getStatus() != null && "revoked".equalsIgnoreCase(vo.getStatus());
    }

    /**
     * 是否为「仅 UI」的助手段：思考(reasoning) 或人话进度(narration)。
     * <p>
     * 这类行不进 LLM history，否则模型会吃到自己的思考摘抄 / 进度旁白。
     * 其后的 tool 行仍由孤儿 tool 分支组装进上下文。
     *
     * @param vo 落库消息
     * @return true 表示跳过，不写入 ChatMessage 列表
     */
    private static boolean isReasoningSegment(ProjectMessageVO vo) {
        return payloadKindIs(vo, ChatTurnPersistence.PAYLOAD_KIND_REASONING)
                || payloadKindIs(vo, ChatTurnPersistence.PAYLOAD_KIND_NARRATION)
                || payloadKindIs(vo, "narration_suppressed");
    }

    /**
     * 判断 payload.kind 是否等于指定值（与 ChatTurnPersistence 落库约定对齐）。
     *
     * @param vo   消息
     * @param kind 期望的 kind 字符串
     */
    private static boolean payloadKindIs(ProjectMessageVO vo, String kind) {
        Map<String, Object> payload = vo.getPayload();
        if (payload == null || kind == null) {
            return false;
        }
        Object k = payload.get("kind");
        return k != null && kind.equals(String.valueOf(k));
    }

    /** role 归一化：trim + 小写 */
    private static String roleOf(ProjectMessageVO vo) {
        return vo.getRole() == null ? "" : vo.getRole().trim().toLowerCase();
    }

    /** content 空则当 ""，避免 null 传到模型层 */
    private static String textOf(ProjectMessageVO vo) {
        return vo.getContent() != null ? vo.getContent() : "";
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    /** 返回第一个非空白字符串；都没有则 "" */
    private static String firstNonBlank(String... vals) {
        for (String v : vals) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return "";
    }

    /** 过长 tool 结果截断，尾巴加标记方便排查 */
    private static String truncate(String s) {
        if (s == null) {
            return "";
        }
        if (s.length() <= TOOL_RESULT_MAX_CHARS) {
            return s;
        }
        return s.substring(0, TOOL_RESULT_MAX_CHARS) + "\n...(truncated)";
    }

    /**
     * 同一 callId 的「调用定义 + 返回文本」临时桶。
     * 落库是两行，这里先合成一对，再 emit 成 LLM 两条消息。
     */
    private static final class ToolPair {
        /** 与引擎 / 落库一致的 tool_call id */
        final String callId;
        /** 调用定义（name + arguments）；可能先为空，等结果行再补占位 */
        ChatMessage.ToolCall call;
        /** 工具返回给模型看的文本 */
        String resultText;

        ToolPair(String callId) {
            this.callId = callId;
        }
    }
}

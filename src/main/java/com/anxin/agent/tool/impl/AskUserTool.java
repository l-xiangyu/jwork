package com.anxin.agent.tool.impl;

import com.anxin.agent.context.AskUserPauseRegistry;
import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.common.utils.LogUtils;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ask_user：向用户提问并等待回答（可选选项式 + 单/多选）。
 * <p>
 * 对齐 Cursor AskQuestion：支持 {@code questions[]} 结构化多题；多题时工具内一问一答依次弹窗。
 * 兼容：单题 {@code question}+{@code options}+{@code multi}；编号清单塞进 question 时自动拆成连环弹。
 */
@Component
public class AskUserTool implements AgentTool {

    /** 行首编号：1. / 1、 / 1) / （1） */
    private static final Pattern NUMBERED_LINE = Pattern.compile(
            "(?m)^\\s*(?:\\d+[\\.、．\\)]|[（(]\\d+[）)])\\s+(.+?)\\s*$");

    private final AskUserPauseRegistry askUserPauseRegistry;
    private final ObjectMapper objectMapper;

    /**
     * @param askUserPauseRegistry 跨请求暂停/恢复注册表
     * @param objectMapper         JSON 解析（容错 options）
     */
    public AskUserTool(AskUserPauseRegistry askUserPauseRegistry, ObjectMapper objectMapper) {
        this.askUserPauseRegistry = askUserPauseRegistry;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "ask_user";
    }

    @Override
    public String description() {
        return "向用户提问并等待回答（对齐 Cursor 一问一答）。"
                + "优先传 questions 数组（每项含 prompt/question + 可选 options + multi/allowMultiple）；"
                + "多项时系统会依次弹窗，每次只问一题。"
                + "单题可用 question+options+multi。"
                + "封闭题必须把短选项放在 options（禁止写进正文）；禁止把多问编号清单塞进单个 question。"
                + "缺多项时优先每次只问一题，或一次传 questions 多元素由系统拆弹。"
                + "无依据必须问；能自行解决不要问。";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{"questions":{"type":"array","description":"结构化多题（对齐 Cursor）；多项将一问一答依次弹窗","items":{"type":"object","properties":{"id":{"type":"string"},"prompt":{"type":"string","description":"单题正文（优先）"},"question":{"type":"string","description":"单题正文（与 prompt 等效）"},"options":{"type":"array","items":{"type":"string"},"description":"可点选答案；封闭题必填"},"multi":{"type":"boolean","description":"true=多选"},"allowMultiple":{"type":"boolean","description":"同 multi，对齐 Cursor"}},"required":[]}},"question":{"type":"string","description":"单题兼容字段；禁止编号多问清单"},"options":{"type":"array","items":{"type":"string"},"description":"单题可点选项"},"multi":{"type":"boolean","description":"单题多选"}},"required":[]}
                """;
    }

    /**
     * 解析题目 → 依次发出 user_input_required 并阻塞等待 → 汇总回答文本。
     *
     * @return 用户回答；多题时带编号与题干，便于模型对槽
     */
    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        List<QuestionItem> items = resolveQuestions(args);
        if (items.isEmpty()) {
            return "错误：请提供 questions[] 或 question；每次只问一题或用 questions 列出多题";
        }
        List<String> answers = new ArrayList<>(items.size());
        int total = items.size();
        for (int i = 0; i < total; i++) {
            QuestionItem item = items.get(i);
            String answer = askOne(ctx, item, i + 1, total);
            answers.add(answer != null ? answer : "");
            // 用户取消：不再继续后续题
            if (isUserCancelled(answer)) {
                if (total == 1) {
                    return answer != null ? answer : "";
                }
                return formatAnswers(items.subList(0, i + 1), answers)
                        + "\n\n（用户取消，后续 " + (total - i - 1) + " 题未问）";
            }
        }
        return formatAnswers(items, answers);
    }

    private static boolean isUserCancelled(String answer) {
        if (answer == null) {
            return false;
        }
        String s = answer.trim();
        return s.isEmpty() || s.contains("用户取消");
    }

    /**
     * 解析为题目列表：questions[] 优先；否则单题；单题若呈编号多问则拆开（拆后开放题、不套用原 options）。
     */
    List<QuestionItem> resolveQuestions(Map<String, Object> args) {
        List<QuestionItem> fromArray = parseQuestionsArray(args == null ? null : args.get("questions"));
        if (!fromArray.isEmpty()) {
            return fromArray;
        }
        String question = ToolArgs.str(args, "question");
        if (question.isEmpty()) {
            // 个别模型用 prompt 顶层字段
            question = ToolArgs.str(args, "prompt");
        }
        if (question.isEmpty()) {
            return List.of();
        }
        List<String> options = normalizeOptions(args == null ? null : args.get("options"));
        if (options.isEmpty()) {
            Recovered recovered = recoverOptionsFromQuestion(question);
            question = recovered.question;
            options = recovered.options;
        }
        boolean multi = parseMulti(args == null ? null : args.get("multi"))
                || parseMulti(args == null ? null : args.get("allowMultiple"));

        List<String> split = splitNumberedQuestions(question);
        if (split.size() >= 2) {
            LogUtils.info("[ask_user] 编号多问拆成 {} 题依次弹窗", split.size());
            List<QuestionItem> items = new ArrayList<>(split.size());
            for (String q : split) {
                items.add(new QuestionItem(q, List.of(), false));
            }
            return items;
        }
        return List.of(new QuestionItem(question, options, multi));
    }

    /**
     * 将编号清单拆成多题正文；不足 2 项则返回空列表（表示不拆）。
     */
    static List<String> splitNumberedQuestions(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Matcher m = NUMBERED_LINE.matcher(text);
        List<String> items = new ArrayList<>();
        while (m.find()) {
            String body = m.group(1) != null ? m.group(1).trim() : "";
            if (!body.isEmpty()) {
                items.add(body);
            }
        }
        if (items.size() < 2) {
            return List.of();
        }
        return items;
    }

    @SuppressWarnings("unchecked")
    private List<QuestionItem> parseQuestionsArray(Object raw) {
        if (raw == null) {
            return List.of();
        }
        List<?> list;
        if (raw instanceof List<?> l) {
            list = l;
        } else if (raw instanceof String s) {
            list = parseJsonObjectArray(s.trim());
        } else {
            return List.of();
        }
        List<QuestionItem> out = new ArrayList<>();
        for (Object o : list) {
            if (o instanceof Map<?, ?> map) {
                String q = firstNonBlank(
                        strVal(map.get("prompt")),
                        strVal(map.get("question")),
                        strVal(map.get("text")));
                if (q.isEmpty()) {
                    continue;
                }
                List<String> options = normalizeOptions(map.get("options"));
                if (options.isEmpty()) {
                    Recovered recovered = recoverOptionsFromQuestion(q);
                    q = recovered.question;
                    options = recovered.options;
                }
                boolean multi = parseMulti(map.get("multi")) || parseMulti(map.get("allowMultiple"));
                // 单元素正文若仍是编号多问，再拆一层
                List<String> split = splitNumberedQuestions(q);
                if (split.size() >= 2) {
                    for (String part : split) {
                        out.add(new QuestionItem(part, List.of(), false));
                    }
                } else {
                    out.add(new QuestionItem(q, options, multi));
                }
            } else if (o instanceof String s) {
                String q = s.trim();
                if (q.isEmpty()) {
                    continue;
                }
                List<String> split = splitNumberedQuestions(q);
                if (split.size() >= 2) {
                    for (String part : split) {
                        out.add(new QuestionItem(part, List.of(), false));
                    }
                } else {
                    Recovered recovered = recoverOptionsFromQuestion(q);
                    out.add(new QuestionItem(recovered.question, recovered.options, false));
                }
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseJsonObjectArray(String json) {
        if (json == null || !json.startsWith("[")) {
            return List.of();
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node == null || !node.isArray()) {
                return List.of();
            }
            List<Map<String, Object>> out = new ArrayList<>();
            for (JsonNode n : node) {
                if (n == null || n.isNull()) {
                    continue;
                }
                if (n.isTextual()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("prompt", n.asText());
                    out.add(m);
                    continue;
                }
                if (!n.isObject()) {
                    continue;
                }
                Map<String, Object> m = objectMapper.convertValue(n, Map.class);
                if (m != null && !m.isEmpty()) {
                    out.add(m);
                }
            }
            return out;
        } catch (Exception e) {
            return List.of();
        }
    }

    private String askOne(ToolExecutionContext ctx, QuestionItem item, int index, int total) throws Exception {
        AskUserPauseRegistry.WaitHandle handle =
                askUserPauseRegistry.beginWait(ctx.getProjectId(), item.question, ctx.getUserId());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("askId", handle.getAskId());
        payload.put("question", item.question);
        payload.put("projectId", ctx.getProjectId());
        payload.put("multi", item.multi);
        payload.put("askIndex", index);
        payload.put("askTotal", total);
        if (!item.options.isEmpty()) {
            payload.put("options", item.options);
        }
        ctx.getListener().onEvent("user_input_required", payload);
        ctx.getListener().onEvent("log", Map.of(
                "message", "waiting_user_input",
                "askId", handle.getAskId(),
                "askIndex", index,
                "askTotal", total));
        LogUtils.info("[ask_user] 等待回答 askId={} projectId={} index={}/{} options={} multi={}",
                handle.getAskId(), ctx.getProjectId(), index, total, item.options.size(), item.multi);
        return askUserPauseRegistry.awaitAnswer(handle);
    }

    static String formatAnswers(List<QuestionItem> items, List<String> answers) {
        if (items.size() == 1) {
            return answers.isEmpty() ? "" : answers.get(0);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append("\n\n");
            }
            String q = items.get(i).question;
            String a = i < answers.size() ? answers.get(i) : "";
            sb.append('[').append(i + 1).append("] ").append(q).append('\n')
                    .append("答：").append(a != null ? a : "");
        }
        return sb.toString();
    }

    /**
     * 解析 options：原生 List、或整段 JSON 数组字符串。
     */
    List<String> normalizeOptions(Object raw) {
        List<String> fromList = ToolArgs.strList(raw);
        if (fromList.isEmpty()) {
            return fromList;
        }
        if (fromList.size() == 1) {
            List<String> parsed = parseJsonStringArray(fromList.get(0));
            if (!parsed.isEmpty()) {
                return parsed;
            }
        }
        if (!(raw instanceof List) && raw != null) {
            List<String> parsed = parseJsonStringArray(String.valueOf(raw).trim());
            if (!parsed.isEmpty()) {
                return parsed;
            }
        }
        return fromList;
    }

    /**
     * 从 question 末尾/文内抠出 JSON 字符串数组，并清理 question。
     */
    Recovered recoverOptionsFromQuestion(String question) {
        if (question == null || question.isBlank()) {
            return new Recovered(question == null ? "" : question, List.of());
        }
        String q = question.trim();
        int start = q.lastIndexOf('[');
        int end = q.lastIndexOf(']');
        if (start < 0 || end <= start) {
            return new Recovered(q, List.of());
        }
        String candidate = q.substring(start, end + 1).trim();
        List<String> opts = parseJsonStringArray(candidate);
        if (opts.isEmpty()) {
            return new Recovered(q, List.of());
        }
        String cleaned = (q.substring(0, start) + q.substring(end + 1)).trim();
        while (cleaned.endsWith(":") || cleaned.endsWith("：") || cleaned.endsWith("\n")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }
        if (cleaned.isEmpty()) {
            cleaned = "请选择";
        }
        return new Recovered(cleaned, opts);
    }

    private List<String> parseJsonStringArray(String json) {
        if (json == null) {
            return List.of();
        }
        String s = json.trim();
        if (!s.startsWith("[") || !s.endsWith("]")) {
            return List.of();
        }
        try {
            JsonNode node = objectMapper.readTree(s);
            if (node == null || !node.isArray()) {
                return List.of();
            }
            List<String> out = new ArrayList<>();
            for (JsonNode n : node) {
                if (n == null || n.isNull()) {
                    continue;
                }
                String v = n.isValueNode() ? n.asText().trim() : n.toString().trim();
                if (!v.isEmpty()) {
                    out.add(v);
                }
            }
            return out;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static boolean parseMulti(Object raw) {
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw == null) {
            return false;
        }
        String s = String.valueOf(raw).trim();
        return "true".equalsIgnoreCase(s) || "1".equals(s) || "yes".equalsIgnoreCase(s);
    }

    private static String strVal(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private static String firstNonBlank(String... parts) {
        if (parts == null) {
            return "";
        }
        for (String p : parts) {
            if (p != null && !p.isBlank()) {
                return p.trim();
            }
        }
        return "";
    }

    /** 一题：正文 + 选项 + 是否多选 */
    static final class QuestionItem {
        final String question;
        final List<String> options;
        final boolean multi;

        QuestionItem(String question, List<String> options, boolean multi) {
            this.question = question;
            this.options = options != null ? options : List.of();
            this.multi = multi;
        }
    }

    /** question 与从中恢复的 options */
    static final class Recovered {
        final String question;
        final List<String> options;

        Recovered(String question, List<String> options) {
            this.question = question;
            this.options = options != null ? options : List.of();
        }
    }
}

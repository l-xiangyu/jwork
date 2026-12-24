package com.anxin.project.support;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 项目智能命名：轻量调用 OpenAI 兼容 chat/completions；失败则截断首问。
 * <p>
 * 仅服务项目 auto-rename，不引入完整 Agent 栈。
 */
public final class ProjectAutoRenameHelper {

    /** 截断回退最大长度 */
    private static final int FALLBACK_MAX = 40;

    /** 从 choices[0].message.content 粗提取 */
    private static final Pattern CONTENT_PATTERN = Pattern.compile(
            "\"content\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private ProjectAutoRenameHelper() {
    }

    /**
     * 根据首问生成项目名；LLM 不可用或失败时截断 question。
     *
     * @param question 用户首问
     * @return 非空项目名
     */
    public static String generateName(String question) {
        String fallback = truncateFallback(question);
        String apiKey = Config.LLM_API_KEY;
        if (apiKey == null || apiKey.isBlank()) {
            return fallback;
        }
        try {
            String name = callLlm(question.trim());
            if (name.isBlank()) {
                return fallback;
            }
            // 去掉引号与换行，限制长度
            name = name.replace('\n', ' ').replace('\r', ' ').trim();
            if (name.startsWith("\"") && name.endsWith("\"") && name.length() >= 2) {
                name = name.substring(1, name.length() - 1).trim();
            }
            if (name.isEmpty()) {
                return fallback;
            }
            return name.length() > 100 ? name.substring(0, 100) : name;
        } catch (Exception e) {
            LogUtils.warn("auto-rename LLM 失败，回退截断: " + e.getMessage());
            return fallback;
        }
    }

    /**
     * 调用兼容接口生成短标题。
     *
     * @param question 首问
     * @return 模型返回的 content，失败抛异常
     * @throws Exception HTTP / 解析异常
     */
    private static String callLlm(String question) throws Exception {
        String base = Config.LLM_BASE_URL;
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String url = base + "/chat/completions";
        String escaped = escapeJson(question);
        String body = "{"
                + "\"model\":\"" + escapeJson(Config.LLM_MODEL) + "\","
                + "\"temperature\":0.3,"
                + "\"max_tokens\":32,"
                + "\"messages\":["
                + "{\"role\":\"system\",\"content\":\"你是标题助手。根据用户问题生成简洁中文项目标题，不超过20字，不要引号、不要解释。\"},"
                + "{\"role\":\"user\",\"content\":\"" + escaped + "\"}"
                + "]"
                + "}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + Config.LLM_API_KEY)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + response.statusCode() + ": " + truncate(response.body(), 200));
        }
        Matcher m = CONTENT_PATTERN.matcher(response.body());
        if (!m.find()) {
            throw new IllegalStateException("响应无 content");
        }
        return unescapeJson(m.group(1));
    }

    /**
     * 无 LLM 时的截断回退。
     *
     * @param question 首问
     * @return 截断后名称
     */
    static String truncateFallback(String question) {
        if (question == null || question.isBlank()) {
            return "未命名项目";
        }
        String t = question.trim().replace('\n', ' ').replace('\r', ' ');
        return t.length() <= FALLBACK_MAX ? t : t.substring(0, FALLBACK_MAX);
    }

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private static String unescapeJson(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case '"' -> out.append('"');
                    case '\\' -> out.append('\\');
                    case '/' -> out.append('/');
                    case 'u' -> {
                        if (i + 4 < s.length()) {
                            String hex = s.substring(i + 1, i + 5);
                            out.append((char) Integer.parseInt(hex, 16));
                            i += 4;
                        } else {
                            out.append('u');
                        }
                    }
                    default -> out.append(n);
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}

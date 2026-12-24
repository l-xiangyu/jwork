package com.anxin.agent.loader;

import com.anxin.agent.domain.AgentConfig;
import com.anxin.agent.llm.ChatMessage;
import com.anxin.agent.llm.LlmFactory;
import com.anxin.agent.llm.LlmProvider;
import com.anxin.agent.llm.LlmResponse;
import com.anxin.common.utils.JsonUtils;
import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.employee.domain.AiAgentConfig;
import com.anxin.employee.domain.AiPromptSegment;
import com.anxin.employee.mapper.AiAgentConfigMapper;
import com.anxin.employee.mapper.AiPromptSegmentMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Agent 配置加载器。
 * <p>
 * 每次从数据库实时读取并组装，不做进程内缓存。
 */
@Component
public class AgentLoader {

    /** 角色描述塞进路由提示时的最大长度，避免提示词过长 */
    private static final int ROLE_SNIPPET_MAX = 120;

    /** 路由 LLM 超时（秒）：选人应快失败，不宜拖满主对话超时 */
    private static final int DETECT_TIMEOUT_SECONDS = 30;

    /** 从模型回复中抓取疑似 code（字母数字与 - _） */
    private static final Pattern CODE_TOKEN = Pattern.compile("[a-zA-Z][a-zA-Z0-9_\\-]{0,63}");

    private final AiAgentConfigMapper agentConfigMapper;
    private final AiPromptSegmentMapper promptSegmentMapper;
    private final LlmFactory llmFactory;

    /**
     * 构造注入依赖。
     *
     * @param agentConfigMapper   员工配置表
     * @param promptSegmentMapper 提示词片段表
     * @param llmFactory          用于路由选人的 LLM 工厂
     */
    public AgentLoader(AiAgentConfigMapper agentConfigMapper,
                       AiPromptSegmentMapper promptSegmentMapper,
                       LlmFactory llmFactory) {
        this.agentConfigMapper = agentConfigMapper;
        this.promptSegmentMapper = promptSegmentMapper;
        this.llmFactory = llmFactory;
    }

    /**
     * 按员工 code 加载运行时配置（含拼接后的 systemPrompt）。
     *
     * @param code 员工编码
     * @return 配置对象；code 为空或不存在时返回 null
     */
    public AgentConfig getAgent(String code) {
        // 空 code 直接拒绝，避免无意义查库
        if (code == null || code.isBlank()) {
            return null;
        }
        // 只取启用且未删除的记录（不做 code 别名硬编码）
        AiAgentConfig row = agentConfigMapper.selectActiveByCode(code.trim());
        if (row == null) {
            return null;
        }
        return buildConfig(row);
    }

    /**
     * 统计当前启用的员工数量。
     *
     * @return 活跃员工总数
     */
    public int getAgentCount() {
        return agentConfigMapper.countActive();
    }

    /**
     * 根据用户一句话，由大模型在启用员工中选择最合适的 code。
     * <p>
     * 仅在未显式指定员工时使用；模型返回值必须落在启用集合内，否则走兜底。
     *
     * @param userMessage 用户输入
     * @return 员工 code；库中无任何启用员工时返回 null
     */
    public String detectAgent(String userMessage) {
        // 拉取启用员工（含 name/role，供模型判断）
        List<AiAgentConfig> agents = agentConfigMapper.selectActiveAgents();
        if (agents == null || agents.isEmpty()) {
            return null;
        }

        Set<String> activeCodes = new HashSet<>();
        for (AiAgentConfig agent : agents) {
            if (agent.getCode() != null && !agent.getCode().isBlank()) {
                activeCodes.add(agent.getCode().trim());
            }
        }
        if (activeCodes.isEmpty()) {
            return null;
        }

        // 空输入无法判断意图 → 直接兜底，不浪费一次 LLM
        if (userMessage == null || userMessage.isBlank()) {
            return pickFallback(agents);
        }

        // 未配置 API Key 时无法路由，打日志后兜底
        if (Config.LLM_API_KEY == null || Config.LLM_API_KEY.isBlank()) {
            LogUtils.warn("[AgentLoader] 未配置 LLM_API_KEY，detectAgent 使用兜底员工");
            return pickFallback(agents);
        }

        try {
            String chosen = askLlmToChoose(userMessage.trim(), agents);
            String normalized = normalizeChosenCode(chosen, activeCodes);
            if (normalized != null) {
                LogUtils.info("[AgentLoader] detectAgent 模型选择 code={}", normalized);
                return normalized;
            }
            LogUtils.warn("[AgentLoader] detectAgent 模型返回无效 code={}，改用兜底", chosen);
        } catch (Exception e) {
            // 路由失败不能阻断主流程
            LogUtils.warn("[AgentLoader] detectAgent 调用失败，改用兜底: {}", e.getMessage());
        }
        return pickFallback(agents);
    }

    /**
     * 调用 LLM，在候选员工中选出一个 code。
     *
     * @param userMessage 用户原话
     * @param agents      启用员工列表
     * @return 模型原始文本（可能含多余说明）
     */
    private String askLlmToChoose(String userMessage, List<AiAgentConfig> agents) throws Exception {
        String model = Config.LLM_MODEL;
        LlmProvider provider = llmFactory.resolve(model);
        LlmFactory.ProviderCredentials cred = llmFactory.credentialsFor(model);

        // system：约束只输出 code，禁止解释
        String system = "你是员工路由助手。根据用户需求，从候选员工中选择最合适的一个。"
                + "只输出该员工的 code 字符串，不要输出其它任何文字、标点或解释。";

        // user：候选清单 + 用户消息
        StringBuilder user = new StringBuilder();
        user.append("候选员工（code | 名称 | 职责摘要）：\n");
        for (AiAgentConfig agent : agents) {
            user.append("- ")
                    .append(agent.getCode())
                    .append(" | ")
                    .append(nullToEmpty(agent.getName()))
                    .append(" | ")
                    .append(snippet(agent.getRole()))
                    .append('\n');
        }
        user.append("\n用户需求：\n").append(userMessage);

        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(system));
        messages.add(ChatMessage.user(user.toString()));

        // 路由不传 tools，避免模型去调工具
        LlmResponse response = provider.callLlm(
                model,
                messages,
                null,
                cred.apiKey(),
                cred.baseUrl(),
                DETECT_TIMEOUT_SECONDS);
        return response != null ? response.getContent() : "";
    }

    /**
     * 将模型输出规范为启用集合中的 code。
     *
     * @param raw         模型原文
     * @param activeCodes 启用 code 集合
     * @return 合法 code；无法解析则 null
     */
    private static String normalizeChosenCode(String raw, Set<String> activeCodes) {
        if (raw == null || raw.isBlank() || activeCodes == null || activeCodes.isEmpty()) {
            return null;
        }
        // 先取首行并去掉常见包裹符号
        String line = raw.trim().lines().findFirst().orElse("").trim();
        line = stripWrapping(line);

        // 整行恰好是某个 code（大小写不敏感）
        for (String code : activeCodes) {
            if (code.equalsIgnoreCase(line)) {
                return code;
            }
        }

        // 再从文本中扫描 token，按出现顺序找第一个合法 code
        Matcher matcher = CODE_TOKEN.matcher(line);
        while (matcher.find()) {
            String token = matcher.group();
            for (String code : activeCodes) {
                if (code.equalsIgnoreCase(token)) {
                    return code;
                }
            }
        }
        return null;
    }

    /**
     * 去掉首尾引号/反引号/句号等噪声。
     *
     * @param text 原始行
     * @return 清理后文本
     */
    private static String stripWrapping(String text) {
        if (text == null) {
            return "";
        }
        String s = text.trim();
        // 反复剥一层包裹，直到不再变化
        boolean changed = true;
        while (changed && s.length() >= 2) {
            changed = false;
            char first = s.charAt(0);
            char last = s.charAt(s.length() - 1);
            if ((first == '"' && last == '"')
                    || (first == '\'' && last == '\'')
                    || (first == '`' && last == '`')) {
                s = s.substring(1, s.length() - 1).trim();
                changed = true;
            }
        }
        // 去掉末尾句号/分号
        while (!s.isEmpty() && (s.endsWith(".") || s.endsWith("。") || s.endsWith(";") || s.endsWith("；"))) {
            s = s.substring(0, s.length() - 1).trim();
        }
        return s;
    }

    /**
     * 截取角色描述摘要，避免路由提示过长。
     *
     * @param role 原始 role
     * @return 截断后文本
     */
    private static String snippet(String role) {
        String text = nullToEmpty(role).replace('\n', ' ').trim();
        if (text.length() <= ROLE_SNIPPET_MAX) {
            return text;
        }
        return text.substring(0, ROLE_SNIPPET_MAX) + "…";
    }

    /**
     * 将数据库行转换为引擎使用的 {@link AgentConfig}。
     *
     * @param row 员工配置行
     * @return 已拼接 systemPrompt 的配置
     */
    private AgentConfig buildConfig(AiAgentConfig row) {
        AgentConfig config = new AgentConfig();
        config.setCode(row.getCode());
        config.setDisplayName(row.getName());
        // 来源标记便于排查配置出处（非磁盘路径）
        config.setSourcePath("db://" + row.getId());
        config.setRole(nullToEmpty(row.getRole()));
        config.setBaseInstructions(nullToEmpty(row.getBaseInstructions()));
        // tools / skills 在库中为 JSON 数组文本
        config.setTools(JsonUtils.parseStringList(row.getTools()));
        config.setSystemSkills(JsonUtils.parseStringList(row.getSkills()));
        // 1 表示加载全部工作区技能，运行时用 "*" 表达
        config.setWorkspaceSkills(
                row.getWorkspaceSkillsAll() != null && row.getWorkspaceSkillsAll() == 1 ? "*" : "");
        // 系统员工默认 false；库里显式 1 才开（规格 §19.6 P0-5）
        config.setMcpEnabled(row.getMcpEnabled() != null && row.getMcpEnabled() == 1);
        config.setMcpServerAllowlist(JsonUtils.parseStringList(row.getMcpServerAllowlist()));

        // 先按片段 code 列表加载正文，再拼进 systemPrompt
        Map<String, String> promptSegments = loadPromptSegments(row.getPromptSegmentsCode());
        config.setPromptSegments(promptSegments);
        config.setSystemPrompt(buildSystemPrompt(config));
        return config;
    }

    /**
     * 按片段 code JSON 数组批量加载内容，并保持原顺序。
     *
     * @param segmentsCodeJson 片段 code 的 JSON 数组
     * @return 有序 code → content；非法/空输入返回空 Map
     */
    private Map<String, String> loadPromptSegments(String segmentsCodeJson) {
        Map<String, String> ordered = new LinkedHashMap<>();
        List<String> codes = JsonUtils.parseStringList(segmentsCodeJson);
        if (codes.isEmpty()) {
            return ordered;
        }

        // 一次查出后按原 code 顺序回填，避免 N 次单查
        List<AiPromptSegment> segments = promptSegmentMapper.selectByCodes(codes);
        Map<String, String> byCode = new HashMap<>();
        for (AiPromptSegment segment : segments) {
            byCode.put(segment.getCode(), segment.getContent());
        }
        for (String code : codes) {
            String content = byCode.get(code);
            if (content != null) {
                ordered.put(code, content);
            } else {
                // 配置引用了不存在的片段：告警但不中断整份配置加载
                LogUtils.warn("[AgentLoader] prompt 片段未找到: {}", code);
            }
        }
        return ordered;
    }

    /**
     * 拼接 role、基础指令、prompt 片段为完整 systemPrompt。
     *
     * @param config 已填充字段的配置
     * @return 去首尾空白后的提示词
     */
    private String buildSystemPrompt(AgentConfig config) {
        StringBuilder sb = new StringBuilder();
        if (!config.getRole().isEmpty()) {
            sb.append(config.getRole()).append("\n\n");
        }
        if (!config.getBaseInstructions().isEmpty()) {
            sb.append(config.getBaseInstructions()).append("\n\n");
        }
        // LinkedHashMap 保证片段顺序与库配置一致
        for (String content : config.getPromptSegments().values()) {
            if (content != null && !content.isEmpty()) {
                sb.append(content).append("\n\n");
            }
        }
        return sb.toString().trim();
    }

    /**
     * 兜底选择：取启用列表中的第一个（顺序由查库结果决定，不写死某个 code）。
     *
     * @param agents 启用员工（非空）
     * @return 选中的 code；列表异常时 null
     */
    private static String pickFallback(List<AiAgentConfig> agents) {
        if (agents == null) {
            return null;
        }
        for (AiAgentConfig agent : agents) {
            if (agent != null && agent.getCode() != null && !agent.getCode().isBlank()) {
                return agent.getCode().trim();
            }
        }
        return null;
    }

    /**
     * null 转空串，避免后续拼接 NPE。
     *
     * @param value 原始值
     * @return 非 null 字符串
     */
    private static String nullToEmpty(String value) {
        return value != null ? value : "";
    }
}

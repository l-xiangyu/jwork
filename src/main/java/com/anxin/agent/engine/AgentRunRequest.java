package com.anxin.agent.engine;

import com.anxin.agent.context.EngineEventListener;
import com.anxin.agent.domain.AgentConfig;
import com.anxin.agent.llm.ChatMessage;
import com.anxin.skill.domain.vo.SkillMarketItemVO;

import java.util.ArrayList;
import java.util.List;

/**
 * 引擎一次运行请求。
 */
public class AgentRunRequest {

    private String projectId;
    private AgentConfig agentConfig;
    private String userMessage;
    private String model;
    private List<ChatMessage> history = new ArrayList<>();
    private EngineEventListener listener = EngineEventListener.NOOP;

    /** 本轮可用技能元数据（短目录来源；已剔除将全文预载的 @ 技能） */
    private List<SkillMarketItemVO> catalogSkills = new ArrayList<>();
    /** 本轮 @ 预加载：技能名 → 正文 */
    private List<PreloadedSkill> preloadedSkills = new ArrayList<>();
    /** @ 预算截断等提示，注入 system 告知模型/用户侧可见文案由 chat 另发亦可 */
    private List<String> skillNotices = new ArrayList<>();
    /** 本轮 MCP 点名列表；null/空 = 不限制（可见且启用） */
    private List<String> mcpServerAllowlist;
    /** 本轮全部可用技能名（含 @ 的），供 read_skills 校验 */
    private List<String> allowedSkillNames = new ArrayList<>();
    /** 发起会话的用户 ID */
    private String userId;
    /** 发起会话 ID，可空 */
    private String sessionId;
    /** 本轮是否启用联网搜索工具（对话勾选） */
    private boolean internetSearchEnabled;

    /** @return 项目 ID，用于中断/工作区隔离 */
    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    /** @return 编译后的 Agent 配置 */
    public AgentConfig getAgentConfig() {
        return agentConfig;
    }

    public void setAgentConfig(AgentConfig agentConfig) {
        this.agentConfig = agentConfig;
    }

    /** @return 本轮用户输入 */
    public String getUserMessage() {
        return userMessage;
    }

    public void setUserMessage(String userMessage) {
        this.userMessage = userMessage;
    }

    /** @return 模型名，空则由引擎使用默认 */
    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    /** @return 历史消息（不含本轮 system 拼装） */
    public List<ChatMessage> getHistory() {
        return history;
    }

    public void setHistory(List<ChatMessage> history) {
        this.history = history != null ? history : new ArrayList<>();
    }

    /** @return 事件监听器，永不为 null */
    public EngineEventListener getListener() {
        return listener != null ? listener : EngineEventListener.NOOP;
    }

    public void setListener(EngineEventListener listener) {
        this.listener = listener;
    }

    public List<SkillMarketItemVO> getCatalogSkills() {
        return catalogSkills;
    }

    public void setCatalogSkills(List<SkillMarketItemVO> catalogSkills) {
        this.catalogSkills = catalogSkills != null ? catalogSkills : new ArrayList<>();
    }

    public List<PreloadedSkill> getPreloadedSkills() {
        return preloadedSkills;
    }

    public void setPreloadedSkills(List<PreloadedSkill> preloadedSkills) {
        this.preloadedSkills = preloadedSkills != null ? preloadedSkills : new ArrayList<>();
    }

    public List<String> getSkillNotices() {
        return skillNotices;
    }

    public void setSkillNotices(List<String> skillNotices) {
        this.skillNotices = skillNotices != null ? skillNotices : new ArrayList<>();
    }

    public List<String> getMcpServerAllowlist() {
        return mcpServerAllowlist;
    }

    public void setMcpServerAllowlist(List<String> mcpServerAllowlist) {
        this.mcpServerAllowlist = mcpServerAllowlist;
    }

    public List<String> getAllowedSkillNames() {
        return allowedSkillNames;
    }

    public void setAllowedSkillNames(List<String> allowedSkillNames) {
        this.allowedSkillNames = allowedSkillNames != null ? allowedSkillNames : new ArrayList<>();
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    /** @return 本轮是否启用联网搜索 */
    public boolean isInternetSearchEnabled() {
        return internetSearchEnabled;
    }

    public void setInternetSearchEnabled(boolean internetSearchEnabled) {
        this.internetSearchEnabled = internetSearchEnabled;
    }

    /** 已预加载正文的技能 */
    public static final class PreloadedSkill {
        private final String name;
        private final String body;

        public PreloadedSkill(String name, String body) {
            this.name = name;
            this.body = body;
        }

        public String getName() {
            return name;
        }

        public String getBody() {
            return body;
        }
    }
}

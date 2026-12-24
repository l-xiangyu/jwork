package com.anxin.agent.tool;

/**
 * {@link ToolExecutionContext#getExtras()} 约定键。
 */
public final class ToolContextKeys {

    /** 本轮可用技能名集合（{@code Set<String>}），供 read_skills 校验 */
    public static final String ALLOWED_SKILL_NAMES = "allowedSkillNames";
    /** 本轮 MCP server 点名列表（{@code List<String>}）；缺省或空 = 不限制 */
    public static final String MCP_SERVER_ALLOWLIST = "mcpServerAllowlist";

    private ToolContextKeys() {
    }
}

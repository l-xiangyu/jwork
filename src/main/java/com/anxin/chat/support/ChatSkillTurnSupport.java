package com.anxin.chat.support;

import com.anxin.agent.domain.AgentConfig;
import com.anxin.agent.engine.AgentRunRequest;
import com.anxin.config.Config;
import com.anxin.skill.domain.vo.SkillMarketItemVO;
import com.anxin.skill.service.ISkillService;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 【干什么用】
 * 每一轮聊天开始前，把「技能 / MCP」相关信息填进 {@link AgentRunRequest}，供引擎拼系统提示。
 *
 * 要点：
 * - 员工可用技能集 → allowedSkillNames
 * - 员工配置了非空 skills → 视为岗位契约，自动全文预载（用户不必再 @）
 * - 短目录（name+description）与全文预载互斥：已预载的不再进短目录
 * - 本轮 @ 了范围外技能 → 返回 {@link #NO_CAPABILITY}，本轮直接结束
 * - 本轮没再 @，但历史用户话里出现过 @技能名 → 「续挂」正文（避免「保存表单」时技能说明丢了导致猜 URL）
 */
@Component
public class ChatSkillTurnSupport {

    /**
     * 用户 @ 了当前员工用不了的技能时，直接回给用户的文案（客气版，引导换员工）。
     */
    public static final String NO_CAPABILITY = "抱歉，当前员工暂时用不了您提到的这项能力。您可以换一位其他员工再试一次。";

    /** 读技能库：列表、正文加载 */
    private final ISkillService skillService;

    public ChatSkillTurnSupport(ISkillService skillService) {
        this.skillService = skillService;
    }

    /**
     * 从请求体里的 mentions / mcp_servers 抽出技能名、MCP 名。
     * mentions 结构来自前端 TipTap：{ type:'mention', attrs:{ type:'skill'|'mcp', data:{ name } } }
     */
    public ParsedMentions parseMentions(Object mentionsRaw, Object mcpServersRaw) {
        // LinkedHashSet：去重且保持出现顺序
        LinkedHashSet<String> skills = new LinkedHashSet<>();
        LinkedHashSet<String> mcps = new LinkedHashSet<>();
        collectMentions(mentionsRaw, skills, mcps);
        // 兼容旧字段 mcp_servers：字符串列表直接当 MCP 名
        if (mcpServersRaw instanceof List<?> list) {
            for (Object o : list) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    mcps.add(String.valueOf(o).trim());
                }
            }
        }
        return new ParsedMentions(new ArrayList<>(skills), new ArrayList<>(mcps));
    }

    /**
     * 为本轮填好：可用技能名、短目录、岗位/ @ 预载正文、MCP 白名单。
     *
     * @return 若本轮显式 @ 了不可用技能，返回 {@link #NO_CAPABILITY}；正常则 null，引擎继续跑
     */
    public String prepareSkillTurn(AgentRunRequest request, AgentConfig agentConfig, ParsedMentions mentions) {
        // 员工配置里的 skills 字段（空 = 可用库内可添加全集，非空 = 与库求交）
        List<String> agentSkills = agentConfig != null ? agentConfig.getSystemSkills() : List.of();
        // 真正允许本轮使用的技能元数据列表
        List<SkillMarketItemVO> allowed = skillService.resolveAllowedSkills(agentSkills);
        // 只留名字，方便 contains 判断
        Set<String> allowedNames = new LinkedHashSet<>();
        for (SkillMarketItemVO sk : allowed) {
            if (sk != null && sk.getName() != null && !sk.getName().isBlank()) {
                allowedNames.add(sk.getName().trim());
            }
        }
        // 引擎 / read_skills 工具用这套名字做校验
        request.setAllowedSkillNames(new ArrayList<>(allowedNames));

        // ---------- 1) 本轮请求里显式带的 @技能 ----------
        List<String> atSkills = mentions != null ? mentions.skillNames() : List.of();
        Set<String> atSet = new LinkedHashSet<>();
        for (String n : atSkills) {
            if (n == null || n.isBlank()) {
                continue;
            }
            String name = n.trim();
            // 不在可用集：整轮否决（产品要求：告诉用户换员工）
            if (!allowedNames.contains(name)) {
                return NO_CAPABILITY;
            }
            // 文件读不到也当无能力（坏路径 / 未启用等）
            try {
                skillService.loadSkillBody(name);
            } catch (Exception e) {
                return NO_CAPABILITY;
            }
            atSet.add(name);
        }

        // ---------- 2) 本轮没再 @：从历史用户文本续挂曾 @ 过的技能 ----------
        // 典型场景：上轮 @deal-expats 填表，本轮只说「保存表单」——若不续挂，技能里的保存 URL 就不在系统提示里，模型容易猜地址。
        if (atSet.isEmpty()) {
            for (String name : collectStickySkillNames(request, allowedNames)) {
                try {
                    // 能读出正文才续挂；读失败跳过，不整轮杀掉（续挂是增强，不是硬门禁）
                    skillService.loadSkillBody(name);
                    atSet.add(name);
                } catch (Exception e) {
                    // 忽略单个技能失败，继续试下一个
                }
            }
        }

        // ---------- 2b) 员工非空 skills = 岗位契约：默认带上正文（等同创建员工时勾选的技能）----------
        // skills 空/null = 通用员工（如 jai）可用全集，不在此自动灌全文，避免爆上下文。
        boolean boundSkills = agentSkills != null && !agentSkills.isEmpty();
        if (boundSkills) {
            for (String raw : agentSkills) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                String name = raw.trim();
                if (!allowedNames.contains(name) || atSet.contains(name)) {
                    continue;
                }
                try {
                    skillService.loadSkillBody(name);
                    atSet.add(name);
                } catch (Exception e) {
                    // 配置了但读不到：跳过，不整轮失败（与续挂同口径）
                }
            }
        }

        // ---------- 3) 短目录：可用技能里「本轮没全文预载」的，只给 name+description ----------
        List<SkillMarketItemVO> catalog = new ArrayList<>();
        for (SkillMarketItemVO sk : allowed) {
            if (sk == null || sk.getName() == null) {
                continue;
            }
            // 已预载全文的不要再进短目录（互斥，省 token、避免两套说法）
            if (atSet.contains(sk.getName().trim())) {
                continue;
            }
            catalog.add(sk);
        }
        request.setCatalogSkills(catalog);

        // ---------- 4) 按预算把 atSet 正文塞进 preloadedSkills ----------
        // 显式 @ 的名字（本轮 mentions）读失败仍否决；岗位/续挂已在前面试过 load
        Set<String> explicitAt = new LinkedHashSet<>();
        for (String n : atSkills) {
            if (n != null && !n.isBlank()) {
                explicitAt.add(n.trim());
            }
        }
        List<AgentRunRequest.PreloadedSkill> preloaded = new ArrayList<>();
        List<String> notices = new ArrayList<>();
        int count = 0;
        int chars = 0;
        for (String name : atSet) {
            // 个数上限（Config，默认约 5）
            if (count >= Config.AT_SKILL_MAX_COUNT) {
                notices.add("已达技能预载个数上限 " + Config.AT_SKILL_MAX_COUNT + "，未预加载: " + name);
                continue;
            }
            String body;
            try {
                body = skillService.loadSkillBody(name);
            } catch (Exception e) {
                if (explicitAt.contains(name)) {
                    return NO_CAPABILITY;
                }
                continue;
            }
            int bodyLen = body != null ? body.length() : 0;
            // 字数合计上限（Config，默认约 20000）
            if (chars + bodyLen > Config.AT_SKILL_BODY_MAX_CHARS) {
                notices.add("已达技能预载正文合计字数上限 " + Config.AT_SKILL_BODY_MAX_CHARS + "，未预加载: " + name);
                continue;
            }
            preloaded.add(new AgentRunRequest.PreloadedSkill(name, body != null ? body : ""));
            count++;
            chars += bodyLen;
        }
        request.setPreloadedSkills(preloaded);
        request.setSkillNotices(notices);

        // ---------- 5) MCP：员工闸门 + @ 收窄（不改步骤 1–4 Skill 行为）----------
        // 本轮 @mcp / mcp_servers 点名 → 收窄；未点名 → null=Host 按员工白名单挂载全部可见启用 server
        List<String> mcp = mentions != null ? mentions.mcpServerNames() : List.of();
        boolean wantsMcpMention = mcp != null && !mcp.isEmpty();
        boolean mcpEnabled = agentConfig != null && agentConfig.isMcpEnabled();
        // 员工未开 MCP 却 @mcp → 硬失败（与 Skill 越权同一产品口径）
        if (wantsMcpMention && !mcpEnabled) {
            return NO_CAPABILITY;
        }
        if (wantsMcpMention) {
            request.setMcpServerAllowlist(new ArrayList<>(mcp));
        } else {
            request.setMcpServerAllowlist(null);
        }
        // null = 本轮可以继续跑引擎
        return null;
    }

    /**
     * 【续挂】从历史 + 当前用户文本里，找出曾经用 @ 点名、且仍在可用集里的技能名。
     * 只扫 user 角色，避免从助手胡话里误吸技能名。
     */
    private static List<String> collectStickySkillNames(AgentRunRequest request, Set<String> allowedNames) {
        LinkedHashSet<String> found = new LinkedHashSet<>();
        if (allowedNames == null || allowedNames.isEmpty()) {
            return List.of();
        }
        // 历史里每一条用户消息
        if (request.getHistory() != null) {
            for (com.anxin.agent.llm.ChatMessage m : request.getHistory()) {
                if (m == null || m.getRole() == null || !"user".equalsIgnoreCase(m.getRole())) {
                    continue;
                }
                collectAtNamesFromText(m.getContent(), allowedNames, found);
            }
        }
        // 当前这句用户输入（若还带着 @xxx 也能扫到）
        collectAtNamesFromText(request.getUserMessage(), allowedNames, found);
        return new ArrayList<>(found);
    }

    /**
     * 用正则抓文本里的 {@code @技能英文名}，且必须落在 allowedNames 里才收下。
     * 例：{@code @deal-expats 填写一下表单} → deal-expats
     */
    private static void collectAtNamesFromText(String text, Set<String> allowedNames, Set<String> out) {
        if (text == null || text.isBlank() || out == null) {
            return;
        }
        // \w 含字母数字下划线；另允许 . 和 -（技能名常见）
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("@([\\w.-]+)").matcher(text);
        while (m.find()) {
            String name = m.group(1);
            if (allowedNames.contains(name)) {
                out.add(name);
            }
        }
    }

    /**
     * 解析前端 mentions 数组：区分 skill / mcp，取出 data.name。
     */
    @SuppressWarnings("unchecked")
    private static void collectMentions(Object mentionsRaw, Set<String> skills, Set<String> mcps) {
        if (!(mentionsRaw instanceof List<?> list)) {
            return;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) {
                continue;
            }
            Map<String, Object> map = (Map<String, Object>) m;
            // 外层 type 常常是 "mention"
            String type = str(map.get("type"));
            Object attrsObj = map.get("attrs");
            // 有 attrs 用 attrs；没有则整张 map 当 attrs（兼容扁平原数据）
            Map<String, Object> attrs = attrsObj instanceof Map<?, ?> a ? (Map<String, Object>) a : map;
            // 真正类型在 attrs.type：skill / mcp / project_file …
            String mentionType = str(attrs.get("type"));
            if (mentionType.isEmpty()) {
                mentionType = type;
            }
            Object dataObj = attrs.get("data");
            Map<String, Object> data = dataObj instanceof Map<?, ?> d ? (Map<String, Object>) d : Map.of();
            // 名字优先 data.name
            String name = firstNonBlank(str(data.get("name")), str(attrs.get("name")), str(map.get("name")));
            if (name.isEmpty()) {
                continue;
            }
            if ("skill".equalsIgnoreCase(mentionType)) {
                skills.add(name);
            } else if ("mcp".equalsIgnoreCase(mentionType)) {
                mcps.add(name);
            }
        }
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return "";
    }

    /**
     * 解析结果：本轮点名的技能名列表、MCP 名列表（已去重、保序）。
     */
    public record ParsedMentions(List<String> skillNames, List<String> mcpServerNames) {
    }
}

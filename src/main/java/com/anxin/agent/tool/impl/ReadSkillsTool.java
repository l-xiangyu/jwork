package com.anxin.agent.tool.impl;

import com.anxin.agent.tool.AgentTool;
import com.anxin.agent.tool.ToolArgs;
import com.anxin.agent.tool.ToolContextKeys;
import com.anxin.agent.tool.ToolExecutionContext;
import com.anxin.skill.service.ISkillService;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * read_skills：按技能名加载 SKILL.md，或按需读取技能包内相对路径文件。
 */
@Component
public class ReadSkillsTool implements AgentTool {

    private final ISkillService skillService;
    private final ObjectMapper objectMapper;

    /**
     * @param skillService 技能服务
     * @param objectMapper JSON 序列化
     */
    public ReadSkillsTool(ISkillService skillService, ObjectMapper objectMapper) {
        this.skillService = skillService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "read_skills";
    }

    @Override
    public String description() {
        return "加载技能 SKILL.md，或按需读取技能包内相对文件。"
                + "技能正文里的 references/*.md 等路径必须用本工具：skill_names + paths；"
                + "不要用 read_file/list_dir（那些只读工作区）。";
    }

    @Override
    public String parametersJson() {
        return """
                {"type":"object","properties":{"skill_names":{"type":"array","items":{"type":"string"},"description":"技能名列表"},"paths":{"type":"array","items":{"type":"string"},"description":"技能包内相对路径，如 references/workflow.md；缺省则只返回 SKILL.md"}},"required":["skill_names"]}
                """;
    }

    /**
     * 加载技能正文或包内文件；若上下文带有可用范围，则拒绝范围外名称。
     *
     * @return JSON：skills 数组（name/content 或 name/files）或 error
     */
    @Override
    public String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        List<String> names = ToolArgs.strList(args.get("skill_names"));
        if (names.isEmpty()) {
            names = ToolArgs.strList(args.get("skillNames"));
        }
        if (names.isEmpty()) {
            return objectMapper.writeValueAsString(Map.of("error", "skill_names 不能为空"));
        }
        List<String> paths = ToolArgs.strList(args.get("paths"));
        Set<String> allowed = allowedSkillNames(ctx);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String raw : names) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String skillName = raw.trim();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", skillName);
            if (allowed != null && !allowed.contains(skillName)) {
                row.put("error", "不在本轮可用技能范围内");
                rows.add(row);
                continue;
            }
            try {
                if (paths.isEmpty()) {
                    row.put("content", skillService.loadSkillBody(skillName));
                } else {
                    List<Map<String, Object>> files = new ArrayList<>();
                    for (String pathRaw : paths) {
                        if (pathRaw == null || pathRaw.isBlank()) {
                            continue;
                        }
                        String path = pathRaw.trim();
                        Map<String, Object> fileRow = new LinkedHashMap<>();
                        fileRow.put("path", path);
                        try {
                            fileRow.put("content", skillService.loadSkillPackageFile(skillName, path));
                        } catch (Exception e) {
                            fileRow.put("error", e.getMessage() != null ? e.getMessage() : "加载失败");
                        }
                        files.add(fileRow);
                    }
                    row.put("files", files);
                }
            } catch (Exception e) {
                row.put("error", e.getMessage() != null ? e.getMessage() : "加载失败");
            }
            rows.add(row);
        }
        return objectMapper.writeValueAsString(Map.of("skills", rows));
    }

    @SuppressWarnings("unchecked")
    private static Set<String> allowedSkillNames(ToolExecutionContext ctx) {
        if (ctx == null || ctx.getExtras() == null) {
            return null;
        }
        Object raw = ctx.getExtras().get(ToolContextKeys.ALLOWED_SKILL_NAMES);
        if (raw instanceof Set<?> set) {
            return (Set<String>) set;
        }
        if (raw instanceof Collection<?> col) {
            return Set.copyOf(col.stream().map(String::valueOf).toList());
        }
        return null;
    }
}

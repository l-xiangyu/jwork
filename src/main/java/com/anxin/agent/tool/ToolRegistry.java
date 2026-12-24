package com.anxin.agent.tool;

import com.anxin.common.utils.LogUtils;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 工具注册表：启动挂执行器；对话时按员工 tools ∩ 已实现过滤。
 * <p>
 * 不做：运行时偷加工具、执行后统一落盘。大结果契约由各工具自行负责。
 */
@Component
public class ToolRegistry {

    private final Map<String, ToolDefinition> tools = new LinkedHashMap<>();
    private final ObjectMapper objectMapper;

    /**
     * @param objectMapper JSON 序列化器，用于 buildToolsJson
     */
    public ToolRegistry(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 注册已实现工具；同名覆盖。
     */
    public synchronized void register(String name,
                                      String description,
                                      String parametersJson,
                                      boolean dangerous,
                                      ToolExecutor executor) {
        if (name == null || name.isBlank() || executor == null) {
            return;
        }
        String key = name.trim();
        tools.put(key, new ToolDefinition(key, description, parametersJson, dangerous, executor));
        LogUtils.info("[ToolRegistry] 注册工具 {}", key);
    }

    /**
     * 注册别名，指向已有工具定义（兼容旧名）。
     *
     * @param alias      别名
     * @param targetName 目标工具名
     */
    public synchronized void registerAlias(String alias, String targetName) {
        ToolDefinition target = tools.get(targetName);
        if (target == null || alias == null || alias.isBlank()) {
            return;
        }
        tools.put(alias.trim(), new ToolDefinition(
                alias.trim(),
                target.getDescription(),
                target.getParametersJson(),
                target.isDangerous(),
                target.getExecutor()));
    }

    /**
     * 按名查找工具定义。
     *
     * @return 未注册时返回 null
     */
    public ToolDefinition get(String name) {
        if (name == null) {
            return null;
        }
        return tools.get(name.trim());
    }

    /**
     * 判断工具是否已注册实现。
     */
    public boolean isImplemented(String name) {
        return get(name) != null;
    }

    /**
     * 返回所有已注册工具名（含别名）。
     */
    public Set<String> implementedNames() {
        return new LinkedHashSet<>(tools.keySet());
    }

    /**
     * 员工配置 ∩ 已实现；未实现名丢弃。
     */
    public List<String> filterImplemented(List<String> agentTools) {
        List<String> out = new ArrayList<>();
        if (agentTools == null) {
            return out;
        }
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : agentTools) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String name = raw.trim();
            if (!tools.containsKey(name)) {
                continue;
            }
            if (seen.add(name)) {
                out.add(name);
            }
        }
        return out;
    }

    /**
     * 生成 OpenAI Function Calling tools JSON。
     */
    public String buildToolsJson(List<String> allowedNames) {
        try {
            ArrayNode arr = objectMapper.createArrayNode();
            List<String> names = allowedNames != null ? allowedNames : List.of();
            for (String name : names) {
                ToolDefinition def = get(name);
                if (def == null) {
                    continue;
                }
                ObjectNode item = objectMapper.createObjectNode();
                item.put("type", "function");
                ObjectNode fn = objectMapper.createObjectNode();
                fn.put("name", def.getName());
                fn.put("description", def.getDescription() != null ? def.getDescription() : "");
                fn.set("parameters", objectMapper.readTree(def.getParametersJson()));
                item.set("function", fn);
                arr.add(item);
            }
            return objectMapper.writeValueAsString(arr);
        } catch (Exception e) {
            LogUtils.warn("[ToolRegistry] buildToolsJson 失败: {}", e.getMessage());
            return "[]";
        }
    }

    /**
     * 执行工具（不做审批；审批由引擎挂钩）。原样返回工具结果，不做体积后处理。
     *
     * @return 工具结果文本，未实现时返回错误说明
     */
    public String execute(String name, Map<String, Object> args, ToolExecutionContext ctx) throws Exception {
        ToolDefinition def = get(name);
        if (def == null) {
            return "错误：工具未实现或不存在: " + name;
        }
        Map<String, Object> safeArgs = args != null ? args : Map.of();
        return def.getExecutor().execute(safeArgs, ctx);
    }
}

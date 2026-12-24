package com.anxin.agent.turn;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;

/**
 * 合并平台 tools JSON 与本轮附加工具定义。
 */
public final class TurnToolsJson {

    private TurnToolsJson() {}

    /**
     * @param platformToolsJson ToolRegistry.buildToolsJson 产出
     * @param extras            本轮附加工具
     * @param objectMapper      JSON 工具
     */
    public static String merge(String platformToolsJson,
                               List<TurnToolDefinition> extras,
                               ObjectMapper objectMapper) {
        try {
            ArrayNode arr;
            if (platformToolsJson == null || platformToolsJson.isBlank()) {
                arr = objectMapper.createArrayNode();
            } else {
                arr = (ArrayNode) objectMapper.readTree(platformToolsJson);
            }
            if (extras != null) {
                for (TurnToolDefinition def : extras) {
                    if (def == null) {
                        continue;
                    }
                    ObjectNode item = objectMapper.createObjectNode();
                    item.put("type", "function");
                    ObjectNode fn = objectMapper.createObjectNode();
                    fn.put("name", def.name());
                    fn.put("description", def.description() != null ? def.description() : "");
                    fn.set("parameters", objectMapper.readTree(def.parametersJson()));
                    item.set("function", fn);
                    arr.add(item);
                }
            }
            return objectMapper.writeValueAsString(arr);
        } catch (Exception e) {
            return platformToolsJson != null ? platformToolsJson : "[]";
        }
    }
}

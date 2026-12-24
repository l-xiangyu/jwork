package com.anxin.agent.turn;

import java.util.Map;

/**
 * 本轮附加工具定义（与 MCP 无关；可来自任意 TurnToolSource）。
 * 形状对齐 OpenAI function calling：name / description / parameters(JSON Schema)。
 */
public record TurnToolDefinition(String name, String description, String parametersJson) {

    public TurnToolDefinition {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("tool name required");
        }
        if (parametersJson == null || parametersJson.isBlank()) {
            parametersJson = "{\"type\":\"object\",\"properties\":{}}";
        }
        if (description == null) {
            description = "";
        }
    }

    /** 转为与 ToolRegistry.buildToolsJson 单项相同的 Map 结构。 */
    public Map<String, Object> toOpenAiToolMap() {
        return Map.of(
                "type", "function",
                "function", Map.of(
                        "name", name,
                        "description", description,
                        "parameters", parametersJson));
    }
}

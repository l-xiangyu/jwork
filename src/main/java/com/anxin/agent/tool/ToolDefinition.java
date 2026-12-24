package com.anxin.agent.tool;

/**
 * 已注册工具元数据。
 */
public class ToolDefinition {

    private final String name;
    private final String description;
    private final String parametersJson;
    private final boolean dangerous;
    private final ToolExecutor executor;

    /**
     * @param name           工具名
     * @param description    给模型看的描述
     * @param parametersJson JSON Schema
     * @param dangerous      是否需审批
     * @param executor       执行器
     */
    public ToolDefinition(String name,
                          String description,
                          String parametersJson,
                          boolean dangerous,
                          ToolExecutor executor) {
        this.name = name;
        this.description = description;
        this.parametersJson = parametersJson != null ? parametersJson : "{\"type\":\"object\",\"properties\":{}}";
        this.dangerous = dangerous;
        this.executor = executor;
    }

    /** @return 工具名 */
    public String getName() {
        return name;
    }

    /** @return 工具描述 */
    public String getDescription() {
        return description;
    }

    /** @return 参数 JSON Schema */
    public String getParametersJson() {
        return parametersJson;
    }

    /** @return 是否高危工具 */
    public boolean isDangerous() {
        return dangerous;
    }

    /** @return 执行器 */
    public ToolExecutor getExecutor() {
        return executor;
    }
}

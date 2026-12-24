package com.anxin.agent.tool;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 可注册的 Agent 工具：一名一实现类。
 */
public interface AgentTool {

    /** 工具名（Function Calling name） */
    String name();

    /** 给模型看的描述 */
    String description();

    /** JSON Schema（parameters） */
    String parametersJson();

    /**
     * 是否高危（执行前需审批）。
     *
     * @return 默认 false
     */
    default boolean dangerous() {
        return false;
    }

    /**
     * 同义别名（可选）。
     *
     * @return 默认可空列表
     */
    default List<String> aliases() {
        return Collections.emptyList();
    }

    /**
     * 执行工具。
     *
     * @param args 模型传入的参数 Map
     * @param ctx  引擎注入的运行上下文
     * @return 给模型阅读的结果文本
     */
    String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception;
}

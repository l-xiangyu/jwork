package com.anxin.agent.tool;

import java.util.Map;

/**
 * 工具执行器契约。
 */
@FunctionalInterface
public interface ToolExecutor {

    /**
     * @param args 已解析参数
     * @param ctx  运行上下文
     * @return 给模型看的结果文本
     */
    String execute(Map<String, Object> args, ToolExecutionContext ctx) throws Exception;
}

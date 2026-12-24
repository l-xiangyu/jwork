package com.anxin.agent.turn;

import java.util.List;
import java.util.Optional;

/**
 * 本轮额外 tools 提供者（通用扩展点）。
 * <p>
 * AgentEngine 只依赖本接口：合并 LLM tools、按路由表分发调用。
 * 禁止在接口或引擎中出现 MCP 业务分支；MCP Host 是实现类之一。
 */
public interface TurnToolSource {

    /**
     * 为本轮提供附加工具 schema；无能力时返回空列表。
     * 可在此建立本轮会话资源（须在 {@link #endTurn} 释放）。
     */
    List<TurnToolDefinition> extraTools(TurnContext ctx);

    /**
     * 若 toolName 由本源提供，返回路由；否则 empty。
     */
    Optional<TurnToolRoute> route(String toolName, TurnContext ctx);

    /**
     * 回合结束：关闭会话、释放连接。默认空操作。
     */
    default void endTurn(TurnContext ctx) {
        // no-op
    }
}

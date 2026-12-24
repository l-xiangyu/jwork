package com.anxin.agent.context;

/**
 * 引擎事件监听：引擎关键节点回调；SSE 由聊天层挂接。
 */
public interface EngineEventListener {

    /**
     * 事件回调。
     *
     * @param event 事件名：step/thinking/content/tool_call/tool_result/log/history/
     *              approval_required/user_input_required/done/error/aborted
     * @param data  事件数据（可序列化为 JSON 的结构）
     */
    void onEvent(String event, Object data);

    /** 空实现，便于单测与无 SSE 场景 */
    EngineEventListener NOOP = (event, data) -> {
    };
}

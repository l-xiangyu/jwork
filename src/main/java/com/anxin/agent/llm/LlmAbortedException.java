package com.anxin.agent.llm;

/**
 * 流式调用过程中用户中断（或 abortCheck 触发）时抛出。
 */
public class LlmAbortedException extends Exception {

    public LlmAbortedException() {
        super("llm stream aborted");
    }

    public LlmAbortedException(String message) {
        super(message != null ? message : "llm stream aborted");
    }
}

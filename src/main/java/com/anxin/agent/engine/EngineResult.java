package com.anxin.agent.engine;

import com.anxin.agent.llm.ChatMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * 引擎运行结果。
 */
public class EngineResult {

    /** 引擎终态 */
    public enum Status {
        /** 正常完成，有最终答案 */
        DONE,
        /** 用户中断 */
        ABORTED,
        /** 运行错误 */
        ERROR,
        /** 挂起（预留） */
        SUSPENDED
    }

    private Status status = Status.DONE;
    private String finalAnswer = "";
    private String errorMessage = "";
    private List<ChatMessage> messages = new ArrayList<>();
    private int steps;

    /** @return 运行终态 */
    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    /** @return 最终助手文本（DONE 时有效） */
    public String getFinalAnswer() {
        return finalAnswer;
    }

    public void setFinalAnswer(String finalAnswer) {
        this.finalAnswer = finalAnswer != null ? finalAnswer : "";
    }

    /** @return 错误说明（ERROR / ABORTED 时） */
    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage != null ? errorMessage : "";
    }

    /** @return 完整消息历史（含本轮追加） */
    public List<ChatMessage> getMessages() {
        return messages;
    }

    public void setMessages(List<ChatMessage> messages) {
        this.messages = messages != null ? messages : new ArrayList<>();
    }

    /** @return ReAct 循环步数 */
    public int getSteps() {
        return steps;
    }

    public void setSteps(int steps) {
        this.steps = steps;
    }
}

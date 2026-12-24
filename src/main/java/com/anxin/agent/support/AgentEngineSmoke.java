package com.anxin.agent.support;

import com.anxin.agent.context.AskUserPauseRegistry;
import com.anxin.agent.context.ChatInterruptRegistry;
import com.anxin.agent.context.EngineEventListener;
import com.anxin.agent.domain.AgentConfig;
import com.anxin.agent.engine.AgentEngine;
import com.anxin.agent.engine.AgentRunRequest;
import com.anxin.agent.engine.AuditWriter;
import com.anxin.agent.engine.ContextCompressor;
import com.anxin.agent.engine.EngineResult;
import com.anxin.agent.engine.ErrorClassifier;
import com.anxin.agent.engine.RateLimiter;
import com.anxin.agent.engine.domain.AiAuditLog;
import com.anxin.agent.engine.mapper.AiAuditLogMapper;
import com.anxin.agent.llm.ChatMessage;
import com.anxin.agent.llm.LlmFactory;
import com.anxin.agent.llm.MockLlmProvider;
import com.anxin.agent.tool.ToolRegistry;
import com.anxin.approval.domain.ApprovalLog;
import com.anxin.approval.domain.ApprovalStatus;
import com.anxin.approval.service.IApprovalService;
import com.anxin.skill.domain.vo.SkillMarketItemVO;
import com.anxin.skill.service.ISkillService;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 引擎自测：验证 tool_call / 压缩 / 中断（不启 Spring）。
 */
public final class AgentEngineSmoke {

    private AgentEngineSmoke() {
    }

    /**
     * 命令行入口：运行全部自测，失败时 exit(1)。
     */
    public static void main(String[] args) {
        String report = runAll();
        System.out.println(report);
        if (!report.contains("ALL_PASS")) {
            System.exit(1);
        }
    }

    /**
     * 依次执行 tool_call 循环、压缩、中断、错误分类自测。
     *
     * @return 汇总报告，含 ALL_PASS 或 FAIL 说明
     */
    public static String runAll() {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append(testToolCallLoop()).append('\n');
            sb.append(testRuntimeDatetime()).append('\n');
            sb.append(testInternetSearchContext()).append('\n');
            sb.append(testAttachedFilesContext()).append('\n');
            sb.append(testCompress()).append('\n');
            sb.append(testInterrupt()).append('\n');
            sb.append(testErrorClassifier()).append('\n');
            sb.append("ALL_PASS");
        } catch (AssertionError | Exception e) {
            sb.append("FAIL: ").append(e.getMessage());
            e.printStackTrace();
        }
        return sb.toString();
    }

    /**
     * 验证 Mock LLM 触发 tool_call 后引擎能 DONE 并发出关键事件。
     */
    private static String testToolCallLoop() {
        RecordingListener listener = new RecordingListener();
        MockLlmProvider mock = new MockLlmProvider();
        mock.enqueue(MockLlmProvider.toolCall("call1", "echo", "{\"text\":\"hello\"}"));
        mock.enqueue(MockLlmProvider.text("final-answer"));

        ObjectMapper om = JsonMapper.builder().build();
        ToolRegistry registry = new ToolRegistry(om);
        registry.register("echo", "echo",
                "{\"type\":\"object\",\"properties\":{\"text\":{\"type\":\"string\"}}}",
                false,
                (args, ctx) -> "echo:" + args.get("text"));

        AgentEngine engine = buildEngine(mock, registry, om);
        AgentConfig config = new AgentConfig();
        config.setCode("smoke");
        config.setSystemPrompt("test");
        config.setTools(List.of("echo"));

        AgentRunRequest req = new AgentRunRequest();
        req.setProjectId("smoke-project");
        req.setAgentConfig(config);
        req.setUserMessage("hi");
        req.setModel("mock");
        req.setListener(listener);

        EngineResult result = engine.run(req);
        assertTrue(result.getStatus() == EngineResult.Status.DONE, "expect DONE got " + result.getStatus());
        assertTrue("final-answer".equals(result.getFinalAnswer()), "final answer");
        assertTrue(listener.events.contains("tool_call"), "tool_call event");
        assertTrue(listener.events.contains("tool_result"), "tool_result event");
        assertTrue(listener.events.contains("done"), "done event");
        return "PASS tool_call_loop";
    }

    /**
     * 验证每轮 system 含 Asia/Shanghai 运行时时间块。
     */
    private static String testRuntimeDatetime() {
        RecordingListener listener = new RecordingListener();
        MockLlmProvider mock = new MockLlmProvider();
        mock.enqueue(MockLlmProvider.text("ok"));

        ObjectMapper om = JsonMapper.builder().build();
        ToolRegistry registry = new ToolRegistry(om);
        AgentEngine engine = buildEngine(mock, registry, om);
        AgentConfig config = new AgentConfig();
        config.setCode("smoke");
        config.setSystemPrompt("test");
        config.setTools(List.of());

        AgentRunRequest req = new AgentRunRequest();
        req.setProjectId("smoke-datetime");
        req.setAgentConfig(config);
        req.setUserMessage("今天几号");
        req.setModel("mock");
        req.setListener(listener);

        EngineResult result = engine.run(req);
        assertTrue(result.getStatus() == EngineResult.Status.DONE, "expect DONE");
        assertTrue(result.getMessages() != null && !result.getMessages().isEmpty(), "messages empty");
        ChatMessage system = result.getMessages().get(0);
        assertTrue("system".equals(system.getRole()), "first role");
        String content = system.getContent() != null ? system.getContent() : "";
        assertTrue(content.contains("<runtime_context>"), "missing runtime_context");
        assertTrue(content.contains("Asia/Shanghai (UTC+8)"), "missing timezone");
        assertTrue(content.contains("Current datetime:"), "missing Current datetime");
        // yyyy-MM-dd
        assertTrue(content.matches("(?s).*Current datetime: \\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}.*"),
                "datetime format");
        return "PASS runtime_datetime";
    }

    /**
     * 验证开启联网时 system 注入 internet_search_rules；关闭时不注入。
     */
    private static String testInternetSearchContext() {
        ObjectMapper om = JsonMapper.builder().build();
        ToolRegistry registry = new ToolRegistry(om);
        AgentConfig config = new AgentConfig();
        config.setCode("smoke");
        config.setSystemPrompt("test");
        config.setTools(List.of());

        AgentRunRequest on = new AgentRunRequest();
        on.setProjectId("smoke-internet-on");
        on.setAgentConfig(config);
        on.setUserMessage("查一下");
        on.setModel("mock");
        on.setInternetSearchEnabled(true);
        on.setListener(new RecordingListener());
        MockLlmProvider mockOn = new MockLlmProvider();
        mockOn.enqueue(MockLlmProvider.text("ok"));
        AgentEngine engineOn = buildEngine(mockOn, registry, om);
        EngineResult onResult = engineOn.run(on);
        String onContent = onResult.getMessages().get(0).getContent();
        assertTrue(onContent != null && onContent.contains("<internet_search_rules>"),
                "enabled: missing internet_search_rules");
        assertTrue(onContent.contains("数据不足"), "enabled: missing gap-fill hint");

        MockLlmProvider mockOff = new MockLlmProvider();
        mockOff.enqueue(MockLlmProvider.text("ok"));
        AgentEngine engineOff = buildEngine(mockOff, registry, om);
        AgentRunRequest off = new AgentRunRequest();
        off.setProjectId("smoke-internet-off");
        off.setAgentConfig(config);
        off.setUserMessage("查一下");
        off.setModel("mock");
        off.setInternetSearchEnabled(false);
        off.setListener(new RecordingListener());
        EngineResult offResult = engineOff.run(off);
        String offContent = offResult.getMessages().get(0).getContent();
        assertTrue(offContent == null || !offContent.contains("<internet_search_rules>"),
                "disabled: should not contain internet_search_rules");
        return "PASS internet_search_context";
    }

    /**
     * 验证 user 含 attached_files 时注入规则；不含则不注入。
     */
    private static String testAttachedFilesContext() {
        ObjectMapper om = JsonMapper.builder().build();
        ToolRegistry registry = new ToolRegistry(om);
        AgentConfig config = new AgentConfig();
        config.setCode("smoke");
        config.setSystemPrompt("test");
        config.setTools(List.of());

        MockLlmProvider mockOn = new MockLlmProvider();
        mockOn.enqueue(MockLlmProvider.text("ok"));
        AgentEngine engineOn = buildEngine(mockOn, registry, om);
        AgentRunRequest on = new AgentRunRequest();
        on.setProjectId("smoke-attach-on");
        on.setAgentConfig(config);
        on.setUserMessage("请分析\n\n<attached_files>\n## manifest\n1. path=`a.pdf`\n</attached_files>\n");
        on.setModel("mock");
        on.setListener(new RecordingListener());
        EngineResult onResult = engineOn.run(on);
        String onContent = onResult.getMessages().get(0).getContent();
        assertTrue(onContent != null && onContent.contains("<attached_files_rules>"),
                "with tag: missing attached_files_rules");
        assertTrue(onContent.contains("jai_corpus") || onContent.contains("read_file"),
                "with tag: missing corpus/read hint");

        MockLlmProvider mockOff = new MockLlmProvider();
        mockOff.enqueue(MockLlmProvider.text("ok"));
        AgentEngine engineOff = buildEngine(mockOff, registry, om);
        AgentRunRequest off = new AgentRunRequest();
        off.setProjectId("smoke-attach-off");
        off.setAgentConfig(config);
        off.setUserMessage("普通提问无附件");
        off.setModel("mock");
        off.setListener(new RecordingListener());
        EngineResult offResult = engineOff.run(off);
        String offContent = offResult.getMessages().get(0).getContent();
        assertTrue(offContent == null || !offContent.contains("<attached_files_rules>"),
                "without tag: should not contain attached_files_rules");
        return "PASS attached_files_context";
    }

    /**
     * 验证 ContextCompressor 能将长历史压到 keepRecent 附近。
     */
    private static String testCompress() {
        ContextCompressor compressor = new ContextCompressor();
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system("sys"));
        for (int i = 0; i < 50; i++) {
            messages.add(ChatMessage.user("msg-" + i + "-" + "x".repeat(20)));
        }
        compressor.compress(messages, 10);
        assertTrue(messages.size() <= 12, "compressed size=" + messages.size());
        assertTrue("system".equals(messages.get(0).getRole()), "keep system");
        return "PASS compress size=" + messages.size();
    }

    /**
     * 验证运行中 interrupt 能使引擎 ABORTED 或发出 aborted 事件。
     */
    private static String testInterrupt() throws Exception {
        RecordingListener listener = new RecordingListener();
        MockLlmProvider mock = new MockLlmProvider();
        for (int i = 0; i < 30; i++) {
            mock.enqueue(MockLlmProvider.toolCall("c" + i, "slow", "{}"));
        }

        ObjectMapper om = JsonMapper.builder().build();
        ToolRegistry registry = new ToolRegistry(om);
        registry.register("slow", "slow",
                "{\"type\":\"object\",\"properties\":{}}",
                false,
                (args, ctx) -> {
                    Thread.sleep(40);
                    return "ok";
                });

        AgentEngine engine = buildEngine(mock, registry, om);
        AgentConfig config = new AgentConfig();
        config.setCode("smoke");
        config.setSystemPrompt("test");
        config.setTools(List.of("slow"));

        String projectId = "smoke-interrupt";
        EngineResult[] holder = new EngineResult[1];
        Thread runner = new Thread(() -> {
            AgentRunRequest req = new AgentRunRequest();
            req.setProjectId(projectId);
            req.setAgentConfig(config);
            req.setUserMessage("go");
            req.setModel("mock");
            req.setListener(listener);
            holder[0] = engine.run(req);
        });
        runner.start();
        Thread.sleep(100);
        engine.interrupt(projectId);
        runner.join(8000);
        assertTrue(holder[0] != null, "result null");
        assertTrue(holder[0].getStatus() == EngineResult.Status.ABORTED
                        || listener.events.contains("aborted"),
                "expect aborted, status=" + holder[0].getStatus() + " events=" + listener.events);
        return "PASS interrupt status=" + holder[0].getStatus();
    }

    /**
     * 验证 ErrorClassifier 对典型错误消息的分类与可重试判断。
     */
    private static String testErrorClassifier() {
        assertTrue(ErrorClassifier.classify(new RuntimeException("HTTP 429 rate limit"))
                == ErrorClassifier.ErrorType.RATE_LIMIT, "rate");
        assertTrue(ErrorClassifier.classify(new RuntimeException("401 unauthorized"))
                == ErrorClassifier.ErrorType.AUTH, "auth");
        assertTrue(!ErrorClassifier.isRetryable(ErrorClassifier.ErrorType.AUTH), "auth no retry");
        return "PASS error_classifier";
    }

    /**
     * 组装不依赖 Spring 的 AgentEngine（Mock LLM + Noop 依赖）。
     */
    private static AgentEngine buildEngine(MockLlmProvider mock, ToolRegistry registry, ObjectMapper om) {
        LlmFactory factory = new LlmFactory(om);
        factory.registerProvider(mock);
        factory.bindModel("mock", "mock");
        AiAuditLogMapper noopMapper = new AiAuditLogMapper() {
            @Override
            public int insert(AiAuditLog row) {
                return 1;
            }

            @Override
            public java.util.List<AiAuditLog> selectPage(String action, String targetType, String status) {
                return java.util.List.of();
            }
        };
        return new AgentEngine(
                factory,
                registry,
                new ChatInterruptRegistry(),
                new AskUserPauseRegistry(),
                new RateLimiter(),
                new ContextCompressor(),
                new AuditWriter(noopMapper),
                new NoopApproval(),
                List.of(),
                JsonMapper.builder().build()
        );
    }

    /**
     * 断言辅助：条件不满足时抛 AssertionError。
     */
    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    /** 记录引擎事件名，供断言 */
    private static final class RecordingListener implements EngineEventListener {
        final List<String> events = new CopyOnWriteArrayList<>();

        @Override
        public void onEvent(String event, Object data) {
            events.add(event);
            System.out.println("[smoke-event] " + event);
        }
    }

    /** 自测用审批桩：始终 APPROVED */
    private static final class NoopApproval implements IApprovalService {
        @Override
        public void register(String requestId, String toolName, String toolArgs,
                             String ownerUserId, String ownerSessionId) {
        }

        @Override
        public ApprovalStatus getStatus(String requestId) {
            return ApprovalStatus.APPROVED;
        }

        @Override
        public void submitApproval(String requestId, boolean approved) {
        }

        @Override
        public List<ApprovalLog> listHistory(int limit) {
            return List.of();
        }
    }

    /** 自测用技能桩：返回空内容 */
    private static final class NoopSkill implements ISkillService {
        @Override
        public List<SkillMarketItemVO> listMarketplace() {
            return List.of();
        }

        @Override
        public List<SkillMarketItemVO> listLibraryAddableSkills() {
            return List.of();
        }

        @Override
        public List<SkillMarketItemVO> resolveAllowedSkills(List<String> agentSkillNames) {
            return List.of();
        }

        @Override
        public String loadSkillBody(String name) {
            return "";
        }

        @Override
        public String loadSkillPackageFile(String name, String relativePath) {
            return "";
        }

        @Override
        public Map<String, Object> listAdminSkills(String status) {
            return Map.of();
        }

        @Override
        public void reloadFromDirectory() {
        }

        @Override
        public void deleteSkill(String name) {
        }

        @Override
        public void toggleSkill(String name, String action) {
        }

        @Override
        public String importAdminSkill(MultipartFile file) throws IOException {
            return "";
        }

        @Override
        public Map<String, Object> importUserSkill(byte[] data, String filename) throws IOException {
            return Map.of();
        }

        @Override
        public Map<String, Object> getSkillContent(String name) {
            return Map.of("content", "");
        }

        @Override
        public void toggleUserCreatedSkill(String name, String action) {
        }

        @Override
        public void saveSkill(String name, String content) {
        }

        @Override
        public void exportUserCreatedZip(OutputStream outputStream) throws IOException {
        }

        @Override
        public void exportZip(OutputStream outputStream) throws IOException {
        }

        @Override
        public Map<String, Object> listUserSkills() {
            return Map.of();
        }

        @Override
        public void updateUserSkill(String skillName, String action) {
        }
    }
}

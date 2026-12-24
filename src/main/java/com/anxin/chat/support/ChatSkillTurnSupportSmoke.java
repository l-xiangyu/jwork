package com.anxin.chat.support;

import com.anxin.agent.domain.AgentConfig;
import com.anxin.agent.engine.AgentRunRequest;
import com.anxin.skill.domain.vo.SkillMarketItemVO;
import com.anxin.skill.service.ISkillService;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 员工非空 skills → 自动预载正文（无 Spring / 无外网）。
 */
public final class ChatSkillTurnSupportSmoke {

    private ChatSkillTurnSupportSmoke() {
    }

    public static void main(String[] args) {
        String report = runAll();
        System.out.println(report);
        if (!report.contains("ALL_PASS")) {
            System.exit(1);
        }
    }

    public static String runAll() {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append(testBoundSkillsAutoPreload()).append('\n');
            sb.append(testOpenSkillsNoAutoPreload()).append('\n');
            sb.append(testExplicitAtStillWorks()).append('\n');
            sb.append("ALL_PASS");
        } catch (AssertionError | Exception e) {
            sb.append("FAIL: ").append(e.getMessage());
            e.printStackTrace();
        }
        return sb.toString();
    }

    /** 专用员工：勾了 skill → 不 @ 也全文预载，且不进短目录。 */
    private static String testBoundSkillsAutoPreload() {
        Map<String, String> bodies = new LinkedHashMap<>();
        bodies.put("private-equity-investment-dd", "DEFAULT HTML REPORT\nstandalone .html");
        ChatSkillTurnSupport support = new ChatSkillTurnSupport(stub(bodies));

        AgentConfig agent = new AgentConfig();
        agent.setSystemSkills(List.of("private-equity-investment-dd"));

        AgentRunRequest req = new AgentRunRequest();
        req.setUserMessage("帮我写尽调报告");
        String err = support.prepareSkillTurn(req, agent, new ChatSkillTurnSupport.ParsedMentions(List.of(), List.of()));
        assertTrue(err == null, "err=" + err);
        assertTrue(req.getPreloadedSkills().size() == 1, "preload size");
        assertTrue("private-equity-investment-dd".equals(req.getPreloadedSkills().get(0).getName()), "name");
        assertTrue(req.getPreloadedSkills().get(0).getBody().contains("DEFAULT HTML"), "body");
        assertTrue(req.getCatalogSkills() == null || req.getCatalogSkills().isEmpty(), "catalog empty");
        return "PASS bound_skills_auto_preload";
    }

    /** 通用员工 skills 空：不自动灌全文。 */
    private static String testOpenSkillsNoAutoPreload() {
        Map<String, String> bodies = new LinkedHashMap<>();
        bodies.put("alpha", "body-a");
        bodies.put("beta", "body-b");
        ChatSkillTurnSupport support = new ChatSkillTurnSupport(stub(bodies));

        AgentConfig agent = new AgentConfig();
        agent.setSystemSkills(List.of());

        AgentRunRequest req = new AgentRunRequest();
        req.setUserMessage("随便问问");
        String err = support.prepareSkillTurn(req, agent, new ChatSkillTurnSupport.ParsedMentions(List.of(), List.of()));
        assertTrue(err == null, "err");
        assertTrue(req.getPreloadedSkills() == null || req.getPreloadedSkills().isEmpty(), "no preload");
        assertTrue(req.getCatalogSkills() != null && req.getCatalogSkills().size() == 2, "catalog");
        return "PASS open_skills_no_auto_preload";
    }

    /** 显式 @ 仍预载（开放员工）。 */
    private static String testExplicitAtStillWorks() {
        Map<String, String> bodies = new LinkedHashMap<>();
        bodies.put("alpha", "body-a");
        bodies.put("beta", "body-b");
        ChatSkillTurnSupport support = new ChatSkillTurnSupport(stub(bodies));

        AgentConfig agent = new AgentConfig();
        agent.setSystemSkills(null);

        AgentRunRequest req = new AgentRunRequest();
        req.setUserMessage("用一下");
        String err = support.prepareSkillTurn(
                req, agent, new ChatSkillTurnSupport.ParsedMentions(List.of("beta"), List.of()));
        assertTrue(err == null, "err");
        assertTrue(req.getPreloadedSkills().size() == 1, "preload");
        assertTrue("beta".equals(req.getPreloadedSkills().get(0).getName()), "beta");
        assertTrue(req.getCatalogSkills().size() == 1, "catalog has alpha only");
        return "PASS explicit_at";
    }

    private static ISkillService stub(Map<String, String> bodies) {
        return (ISkillService) Proxy.newProxyInstance(
                ISkillService.class.getClassLoader(),
                new Class<?>[]{ISkillService.class},
                (proxy, method, args) -> {
                    String m = method.getName();
                    if ("resolveAllowedSkills".equals(m)) {
                        @SuppressWarnings("unchecked")
                        List<String> agentSkillNames = args != null && args.length > 0
                                ? (List<String>) args[0] : null;
                        List<String> names;
                        if (agentSkillNames == null || agentSkillNames.isEmpty()) {
                            names = new ArrayList<>(bodies.keySet());
                        } else {
                            names = new ArrayList<>();
                            for (String n : agentSkillNames) {
                                if (n != null && bodies.containsKey(n.trim())) {
                                    names.add(n.trim());
                                }
                            }
                        }
                        List<SkillMarketItemVO> out = new ArrayList<>();
                        for (String n : names) {
                            SkillMarketItemVO vo = new SkillMarketItemVO();
                            vo.setName(n);
                            vo.setDescription("desc-" + n);
                            out.add(vo);
                        }
                        return out;
                    }
                    if ("loadSkillBody".equals(m)) {
                        String name = (String) args[0];
                        String body = bodies.get(name);
                        if (body == null) {
                            throw new IllegalArgumentException("missing " + name);
                        }
                        return body;
                    }
                    if ("toString".equals(m)) {
                        return "StubSkills";
                    }
                    if ("hashCode".equals(m)) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(m)) {
                        return proxy == args[0];
                    }
                    throw new UnsupportedOperationException(m);
                });
    }

    private static void assertTrue(boolean c, String m) {
        if (!c) {
            throw new AssertionError(m);
        }
    }
}

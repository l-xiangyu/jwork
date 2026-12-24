package com.anxin.agent.support.stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * StageProgress 自测（无 Spring）。
 */
public final class StageProgressSmoke {

    private StageProgressSmoke() {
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
            List<String> events = new ArrayList<>();
            AtomicReference<Map<String, Object>> last = new AtomicReference<>();
            StageProgress.bind((event, data) -> {
                events.add(event);
                last.set(data);
            });
            try {
                StageProgress.documentRecognition("running", "文档识别中：a.pdf · 第 2/5 页", 2, 5, "a.pdf");
            } finally {
                StageProgress.unbind();
            }
            assertTrue(events.size() == 1 && StageProgress.EVENT.equals(events.get(0)), "event");
            Map<String, Object> p = last.get();
            assertTrue(p != null && "document_recognition".equals(p.get("name")), "name");
            assertTrue(Integer.valueOf(2).equals(p.get("current")), "current");
            assertTrue("文档识别中：a.pdf · 第 2/5 页".equals(p.get("message")), "message");
            // unbound: no throw, no add
            StageProgress.documentRecognition("running", "should-ignore", 1, 1, null);
            assertTrue(events.size() == 1, "unbound silent");
            sb.append("PASS stage_progress\nALL_PASS");
        } catch (AssertionError | Exception e) {
            sb.append("FAIL: ").append(e.getMessage());
            e.printStackTrace();
        }
        return sb.toString();
    }

    private static void assertTrue(boolean c, String m) {
        if (!c) {
            throw new AssertionError(m);
        }
    }
}

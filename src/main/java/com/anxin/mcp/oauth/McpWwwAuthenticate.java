package com.anxin.mcp.oauth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 解析 {@code WWW-Authenticate}（RFC6750 / RFC9728 §5.1），提取 resource_metadata / scope。
 */
public final class McpWwwAuthenticate {

    private static final Pattern PARAM = Pattern.compile(
            "([a-zA-Z0-9_\\-]+)\\s*=\\s*(\"([^\"]*)\"|([^,\\s]+))",
            Pattern.CASE_INSENSITIVE);

    private McpWwwAuthenticate() {
    }

    public static Parsed parse(String header) {
        Parsed out = new Parsed();
        if (header == null || header.isBlank()) {
            return out;
        }
        out.raw = header.trim();
        String lower = out.raw.toLowerCase(Locale.ROOT);
        out.bearer = lower.startsWith("bearer");
        Matcher m = PARAM.matcher(out.raw);
        while (m.find()) {
            String key = m.group(1).toLowerCase(Locale.ROOT);
            String val = m.group(3) != null ? m.group(3) : m.group(4);
            if (val == null) {
                continue;
            }
            out.params.put(key, val);
            if ("resource_metadata".equals(key)) {
                out.resourceMetadata = val;
            } else if ("scope".equals(key)) {
                out.scope = val;
            } else if ("error".equals(key)) {
                out.error = val;
            }
        }
        return out;
    }

    /** 从多值头合并解析（取首个含 resource_metadata 的）。 */
    public static Parsed parseFirst(List<String> headers) {
        if (headers == null || headers.isEmpty()) {
            return new Parsed();
        }
        Parsed best = new Parsed();
        for (String h : headers) {
            Parsed p = parse(h);
            if (p.resourceMetadata != null && !p.resourceMetadata.isBlank()) {
                return p;
            }
            if (best.raw == null && p.raw != null) {
                best = p;
            }
        }
        return best;
    }

    public static final class Parsed {
        public String raw;
        public boolean bearer;
        public String resourceMetadata;
        public String scope;
        public String error;
        public final Map<String, String> params = new LinkedHashMap<>();

        public List<String> scopes() {
            if (scope == null || scope.isBlank()) {
                return List.of();
            }
            List<String> list = new ArrayList<>();
            for (String p : scope.trim().split("\\s+")) {
                if (!p.isBlank()) {
                    list.add(p);
                }
            }
            return list;
        }
    }
}

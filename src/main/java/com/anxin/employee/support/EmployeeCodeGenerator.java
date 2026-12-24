package com.anxin.employee.support;

import java.util.Locale;

/**
 * 自定义员工 agentCode 生成。
 */
public final class EmployeeCodeGenerator {

    /**
     * 私有构造，禁止实例化。
     */
    private EmployeeCodeGenerator() {
    }

    /**
     * 根据员工名称生成唯一 agentCode。
     * <p>规则：名称转小写 → 非字母数字/中文替换为连字符 → 追加时间戳后缀。</p>
     *
     * @param name 员工名称
     * @return 如 writer_12345 格式的唯一编码
     */
    public static String generate(String name) {
        // 规范化名称：小写、去首尾连字符，非法字符替换为 -
        String base = name == null ? "" : name.toLowerCase(Locale.ROOT).trim()
            .replaceAll("[^a-z0-9\\u4e00-\\u9fff]+", "-")
            .replaceAll("^-|-$", "");
        // 名称为空时兜底为 custom
        if (base.isEmpty()) {
            base = "custom";
        }
        // 追加毫秒时间戳后 5 位，降低碰撞概率
        return base + "_" + (System.currentTimeMillis() % 100000);
    }
}

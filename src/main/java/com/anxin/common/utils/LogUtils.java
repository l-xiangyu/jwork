package com.anxin.common.utils;

import com.anxin.common.utils.LogUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 统一日志工具类。
 *
 * 日志按级别分离到不同文件和 appender：
 * - INFO 级别 → sys-info （含控制台）
 * - ERROR 级别 → sys-error （含控制台）
 * - WARN 级别 → 同时写入 info 和 error
 *
 * 用法示例：
 *   LogUtils.info("Agent {} 已启动，工具: {}", agentName, toolList);
 *   LogUtils.error("数据库连接失败", exception);
 *   LogUtils.warn("配置项 {} 使用默认值", configKey);
 */
public class LogUtils {

    // INFO 级别日志记录器（也可用于 debug/trace/warn）
    private static final Logger infoLogger = LoggerFactory.getLogger("sys-info");

    // ERROR 级别日志记录器
    private static final Logger errorLogger = LoggerFactory.getLogger("sys-error");

    // ── INFO 级别 ──

    /**
     * 记录 INFO 日志。
     * @param msg 日志消息
     */
    public static void info(String msg) {
        infoLogger.info(msg);
    }

    /**
     * 记录带一个参数的 INFO 日志（SLF4J 格式化）。
     * 占位符 {} 会被 arg 替换，避免字符串拼接。
     * @param format 日志格式，如 "Agent {} 已启动"
     * @param arg 参数值
     */
    public static void info(String format, Object arg) {
        infoLogger.info(format, arg);
    }

    /**
     * 记录带多个参数的 INFO 日志。
     * @param format 日志格式
     * @param arguments 参数数组
     */
    public static void info(String format, Object... arguments) {
        infoLogger.info(format, arguments);
    }

    // ── DEBUG 级别 ──

    /**
     * 记录 DEBUG 日志（开发调试用，生产环境可关闭）。
     * @param msg 调试消息
     */
    public static void debug(String msg) {
        infoLogger.debug(msg);
    }

    /**
     * 记录带参数的 DEBUG 日志。
     * @param format 日志格式
     * @param arguments 参数数组
     */
    public static void debug(String format, Object... arguments) {
        infoLogger.debug(format, arguments);
    }

    // ── WARN 级别 ──

    /**
     * 记录 WARN 警告日志。
     * 警告表示出现了预期外的状况，但不影响系统继续运行。
     * @param msg 警告消息
     */
    public static void warn(String msg) {
        infoLogger.warn(msg);
        errorLogger.warn(msg);
    }

    /**
     * 记录带参数的 WARN 日志。
     * @param format 日志格式
     * @param arguments 参数数组
     */
    public static void warn(String format, Object... arguments) {
        infoLogger.warn(format, arguments);
        errorLogger.warn(format, arguments);
    }

    // ── ERROR 级别 ──

    /**
     * 记录 ERROR 错误日志（不含异常堆栈）。
     * @param msg 错误消息
     */
    public static void error(String msg) {
        errorLogger.error(msg);
    }

    /**
     * 记录 ERROR 错误日志（含异常堆栈）。
     * @param msg 错误消息
     * @param e 异常对象
     */
    public static void error(String msg, Throwable e) {
        errorLogger.error(msg, e);
    }

    /**
     * 记录带参数的 ERROR 日志。
     * @param format 日志格式
     * @param arguments 参数数组
     */
    public static void error(String format, Object... arguments) {
        errorLogger.error(format, arguments);
    }

    // ── TRACE 级别 ──

    /**
     * 记录 TRACE 跟踪日志（最详细的级别，仅用于逐行追踪）。
     * @param msg 跟踪消息
     */
    public static void trace(String msg) {
        infoLogger.trace(msg);
    }

    // ── 辅助方法 ──

    /**
     * 将对象包裹在方括号中，用于日志中的标签格式化。
     * 例如 getBlock("Agent-1") 返回 "[Agent-1]"
     */
    public static String getBlock(Object msg) {
        if (msg == null) {
            return "[]";
        }
        return "[" + msg + "]";
    }

    /**
     * 从异常中提取简洁的错误描述（含类名、方法名、行号）。
     * 适用于快速定位问题来源。
     */
    public static String getErrorMsg(Exception e) {
        try {
            StackTraceElement[] stack = e.getStackTrace();
            if (stack != null && stack.length > 0) {
                StackTraceElement el = stack[0];
                return el.getClassName() + "." + el.getMethodName() + ":" + el.getLineNumber()
                    + " | (" + el.getFileName() + ") "
                    + (e.getMessage() == null ? e.toString() : e.getMessage());
            }
            return e.getMessage() == null ? e.toString() : e.getMessage();
        } catch (Exception e1) {
            return "获取错误信息失败!";
        }
    }
}

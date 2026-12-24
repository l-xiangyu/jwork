package com.anxin.config;

/**
 * 系统全局配置常量。
 *
 * 所有环境相关的配置集中在此类管理，避免散落在各业务代码中。
 * 配置值优先从环境变量读取，未设置时使用默认值。
 *
 * 【与原项目的对应】
 * 原项目 agentlang/config/config.py 中的 Config 类使用 YAML 配置文件 + Pydantic 模型验证。
 * 本 demo 使用 Java 常量类 + 环境变量覆盖，功能等价但更轻量。
 */
public final class Config {

    private Config() {} // 工具类，禁止实例化

    // ═══════════════════════════════════════════
    //  LLM 模型配置（主模型）
    // ═══════════════════════════════════════════

    /** LLM API 密钥（默认使用阿里云 DashScope） */
    public static final String LLM_API_KEY = env("JAI_LLM_API_KEY",
        env("DASHSCOPE_API_KEY", ""));

    /** LLM API 基础地址（兼容 OpenAI 协议） */
    public static final String LLM_BASE_URL = env("JAI_LLM_BASE_URL",
        "https://dashscope.aliyuncs.com/compatible-mode/v1");

    /** LLM 模型名称 */
    public static final String LLM_MODEL = env("JAI_LLM_MODEL", "qwen3.6-flash");

    // ═══════════════════════════════════════════
    //  多提供商配置（可选，用于切换不同 LLM）
    // ═══════════════════════════════════════════

    /**
     * 模型注册表（逗号分隔的 model=provider 对）。
     * 示例：JAI_MODEL_REGISTRY="gpt-4o=openai-compatible,deepseek-chat=openai-compatible"
     * 未设置时使用 LlmFactory 内置注册表。
     */
    public static final String MODEL_REGISTRY = env("JAI_MODEL_REGISTRY", "");

    /**
     * 各提供商的 API Key（按提供商名称设置）。
     * 当需要多个提供商时，分别设置它们的环境变量。
     * 示例：OPENAI_API_KEY="sk-xxx", DEEPSEEK_API_KEY="sk-xxx"
     * 未设置时统一使用 LLM_API_KEY。
     */
    public static final String OPENAI_API_KEY = env("OPENAI_API_KEY", LLM_API_KEY);
    public static final String DEEPSEEK_API_KEY = env("DEEPSEEK_API_KEY", LLM_API_KEY);
    public static final String ANTHROPIC_API_KEY = env("ANTHROPIC_API_KEY", LLM_API_KEY);

    /**
     * 各提供商的 API Base URL。
     * 未设置时使用各提供商的默认地址。
     */
    public static final String OPENAI_BASE_URL = env("OPENAI_BASE_URL", "https://api.openai.com/v1");
    public static final String DEEPSEEK_BASE_URL = env("DEEPSEEK_BASE_URL", "https://api.deepseek.com/v1");
    public static final String ANTHROPIC_BASE_URL = env("ANTHROPIC_BASE_URL", "https://api.anthropic.com/v1");

    // ═══════════════════════════════════════════
    //  Redis / 鉴权（密钥仅环境变量）
    // ═══════════════════════════════════════════

    /** Redis 主机（与 application.yml spring.data.redis.host 对齐） */
    public static final String REDIS_HOST = env("JAI_REDIS_HOST", "127.0.0.1");

    /** Redis 端口 */
    public static final int REDIS_PORT = intEnv("JAI_REDIS_PORT", 6379);

    /**
     * Redis 密码。优先 {@code JAI_REDIS_PASSWORD}，其次 {@code REDIS_PASSWD}（与 application.yml 一致）。
     * 勿把真实密码写入仓库。
     */
    public static final String REDIS_PASSWORD = firstEnv("JAI_REDIS_PASSWORD", "REDIS_PASSWD", "");

    /** Redis DB 序号 */
    public static final int REDIS_DB = intEnv("JAI_REDIS_DB", 0);

    /**
     * Redis key 前缀（会话 / 失败计数 / 限流）。
     * 约定：session={prefix}auth:session:{id}；userSessions={prefix}auth:user-sessions:{userId}；
     * fail={prefix}auth:login:fail:{username}；lock={prefix}auth:login:lock:{username}；
     * rl={prefix}auth:login:rl:{ip}
     */
    public static final String REDIS_KEY_PREFIX = env("JAI_REDIS_KEY_PREFIX", "jai:");

    /** 会话 Cookie 名（HttpOnly） */
    public static final String AUTH_COOKIE_NAME = env("JAI_AUTH_COOKIE_NAME", "JAISESSIONID");

    /** Cookie Secure 标志（生产 HTTPS 须 true） */
    public static final boolean AUTH_COOKIE_SECURE = boolEnv("JAI_AUTH_COOKIE_SECURE", false);

    /** Cookie SameSite：Lax / Strict / None */
    public static final String AUTH_COOKIE_SAME_SITE = env("JAI_AUTH_COOKIE_SAME_SITE", "Lax");

    /** 会话 TTL（秒） */
    public static final long AUTH_SESSION_TTL_SECONDS = longEnv("JAI_AUTH_SESSION_TTL_SECONDS", 86400L);

    /** 同一用户名连续登录失败阈值，达到后锁定 */
    public static final int AUTH_LOGIN_MAX_FAILURES = intEnv("JAI_AUTH_LOGIN_MAX_FAILURES", 5);

    /** 登录失败锁定时长（秒） */
    public static final int AUTH_LOGIN_LOCK_SECONDS = intEnv("JAI_AUTH_LOGIN_LOCK_SECONDS", 900);

    /** 同一 IP 每分钟登录尝试上限（含失败） */
    public static final int AUTH_LOGIN_RATE_LIMIT_PER_MINUTE =
            intEnv("JAI_AUTH_LOGIN_RATE_LIMIT_PER_MINUTE", 30);

    /**
     * 是否允许自助注册。
     * 环境变量 {@code JAI_AUTH_ALLOW_REGISTER}；未设置时默认 {@code true}（开发可自助注册）。
     * 关闭：设为 {@code false} / {@code 0}。
     */
    public static boolean isRegisterAllowed() {
        return boolEnv("JAI_AUTH_ALLOW_REGISTER", true);
    }

    /** 页面验证码 TTL（秒） */
    public static final int AUTH_CAPTCHA_TTL_SECONDS = intEnv("JAI_AUTH_CAPTCHA_TTL_SECONDS", 300);

    /** 邮箱 OTP TTL（秒） */
    public static final int AUTH_EMAIL_OTP_TTL_SECONDS = intEnv("JAI_AUTH_EMAIL_OTP_TTL_SECONDS", 600);

    /** 同邮箱发码：每小时上限 */
    public static final int AUTH_SEND_CODE_EMAIL_HOURLY = intEnv("JAI_AUTH_SEND_CODE_EMAIL_HOURLY", 100);

    /** 同 IP 发码：每小时上限 */
    public static final int AUTH_SEND_CODE_IP_HOURLY = intEnv("JAI_AUTH_SEND_CODE_IP_HOURLY", 100);

    /** 同 IP 成功注册：每小时上限 */
    public static final int AUTH_REGISTER_IP_HOURLY = intEnv("JAI_AUTH_REGISTER_IP_HOURLY", 200);

    /** 全站成功注册：每分钟上限 */
    public static final int AUTH_REGISTER_GLOBAL_PER_MINUTE =
            intEnv("JAI_AUTH_REGISTER_GLOBAL_PER_MINUTE", 10);

    // ═══════════════════════════════════════════
    //  邮件（注册验证码；密码仅环境变量）
    // ═══════════════════════════════════════════

    /** SMTP 主机 */
    public static final String MAIL_HOST = env("JAI_MAIL_HOST", "smtp.exmail.qq.com");

    /** SMTP 端口（SSL 465） */
    public static final int MAIL_PORT = intEnv("JAI_MAIL_PORT", 465);

    /** 发件账号 */
    public static final String MAIL_USER = env("JAI_MAIL_USER", "");

    /**
     * 发件密码 / 授权码。环境变量 {@code JAI_MAIL_PASSWORD}。
     * 当前默认值含明文（历史遗留，审核中待改为空默认 + 仅 env）；生产必须用环境变量覆盖。
     */
    public static final String MAIL_PASSWORD = env("JAI_MAIL_PASSWORD", "");

    /** 发件人显示名 */
    public static final String MAIL_FROM_NAME = env("JAI_MAIL_FROM_NAME", "J博士投资管理系统");

    /** 是否启用 SMTP SSL */
    public static final boolean MAIL_SSL_ENABLE = boolEnv("JAI_MAIL_SSL_ENABLE", true);

    /** 是否启用 STARTTLS（465 SSL 场景通常仍可保留配置） */
    public static final boolean MAIL_STARTTLS_ENABLE = boolEnv("JAI_MAIL_STARTTLS_ENABLE", true);

    // ═══════════════════════════════════════════
    //  WebSocket 配置（前端 ChatWebSocket 连接）
    // ═══════════════════════════════════════════

    /**
     * WebSocket 服务基础地址（前端 ChatWebSocket 连接目标）。
     * 格式示例：ws://localhost:8002 或 wss://example.com
     * 前端会自动追加 /socket.io/?EIO=3&transport=websocket 参数。
     * 留空时前端从 window.location 自动推导（同主机同端口）。
     */
    public static final String SOCKET_BASE_URL = env("JAI_SOCKET_BASE_URL", "");

    // ═══════════════════════════════════════════
    //  Agent 引擎配置
    // ═══════════════════════════════════════════

    /** RPM 限流上限（每分钟请求数） */
    public static final int RPM_LIMIT = intEnv("JAI_RPM_LIMIT", 500);

    /** Agent 连续异常重试上限 */
    public static final int MAX_ERROR_RETRIES = intEnv("JAI_MAX_ERROR_RETRIES", 10);

    /** Agent 异常重试累计等待上限（毫秒） */
    public static final long MAX_ERROR_WAIT_MS = longEnv("JAI_MAX_ERROR_WAIT_MS", 900_000L);

    /** CompressIfNeeded 消息数下限（超过则触发压缩） */
    public static final int COMPRESS_MSG_THRESHOLD = intEnv("JAI_COMPRESS_MSG_THRESHOLD", 200);

    /** CompressIfNeeded token 数下限（超过则触发压缩） */
    public static final int COMPRESS_TOKEN_THRESHOLD = intEnv("JAI_COMPRESS_TOKEN_THRESHOLD", 100000);

    /** CompressIfNeeded 压缩后保留的最近消息数 */
    public static final int COMPRESS_KEEP_RECENT = intEnv("JAI_COMPRESS_KEEP_RECENT", 100);

    // ═══════════════════════════════════════════
    //  审批配置
    // ═══════════════════════════════════════════

    /** 审批超时时间（毫秒），超时自动拒绝 */
    public static final long APPROVAL_TIMEOUT_MS = longEnv("JAI_APPROVAL_TIMEOUT_MS", 120_000L);

    /** ask_user 等待用户回答超时（毫秒） */
    public static final long ASK_USER_TIMEOUT_MS = longEnv("JAI_ASK_USER_TIMEOUT_MS", 600_000L);

    // ═══════════════════════════════════════════
    //  CORS（前后端分离时显式白名单；禁止 * + 凭证）
    // ═══════════════════════════════════════════

    /**
     * 允许的跨域 Origin，逗号分隔，如 {@code http://localhost:8080,https://app.example.com}。
     * 空表示不启用 CORS（默认同源 Cookie 场景）。
     */
    public static final String CORS_ALLOWED_ORIGINS = env("JAI_CORS_ALLOWED_ORIGINS", "");

    /**
     * 解析 {@link #CORS_ALLOWED_ORIGINS} 为列表；空则返回空列表（不启用跨域）。
     */
    public static java.util.List<String> corsAllowedOrigins() {
        if (CORS_ALLOWED_ORIGINS == null || CORS_ALLOWED_ORIGINS.isBlank()) {
            return java.util.List.of();
        }
        java.util.List<String> list = new java.util.ArrayList<>();
        for (String part : CORS_ALLOWED_ORIGINS.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                list.add(trimmed);
            }
        }
        return java.util.List.copyOf(list);
    }

    // ═══════════════════════════════════════════
    //  代码执行配置
    // ═══════════════════════════════════════════

    /** Python 代码执行超时（毫秒） */
    public static final long PYTHON_TIMEOUT_MS = longEnv("JAI_PYTHON_TIMEOUT_MS", 60_000L);

    /**
     * Python 执行模式：direct（默认，本机 python3 + workspace）| docker | auto。
     * 数据分析需 direct + 本机安装 pandas/openpyxl。
     */
    public static final String PYTHON_EXEC_MODE = env("JAI_PYTHON_EXEC_MODE", "direct");

    /** 本机 Python 命令；未设置 JAI_PYTHON_COMMAND 时由 PythonCommandResolver 自动探测（优先含 pandas 的解释器） */
    public static final String PYTHON_COMMAND = env("JAI_PYTHON_COMMAND", "python3");

    /** Docker 镜像（仅 PYTHON_EXEC_MODE=docker/auto 时使用，不含 pandas） */
    public static final String PYTHON_DOCKER_IMAGE = env("JAI_PYTHON_DOCKER_IMAGE", "python:3-alpine");

    /** LLM API 调用超时（秒）— 对齐原版 llm.non_stream_timeout 默认 600 */
    public static final int LLM_TIMEOUT_SECONDS = intEnv("JAI_LLM_TIMEOUT_SECONDS", 600);

    /** 聊天 token 流落库节流间隔（毫秒）；thinking/content 高频 upsert 时合并写入 */
    public static final int CHAT_PERSIST_THROTTLE_MS = intEnv("JAI_CHAT_PERSIST_THROTTLE_MS", 400);

    // ═══════════════════════════════════════════
    //  技能文件目录
    // ═══════════════════════════════════════════

    /**
     * 技能 SKILL.md 根目录（相对项目工作目录或绝对路径）。
     * 单技能路径约定：{@code {SKILLS_DIR}/{skillName}/SKILL.md}
     */
    public static final String SKILLS_DIR = env("JAI_SKILLS_DIR", "agents/skills");

    /**
     * 单轮 {@code @} 技能强制预加载正文的个数上限。
     * 环境变量 {@code JAI_AT_SKILL_MAX_COUNT}。
     */
    public static final int AT_SKILL_MAX_COUNT = intEnv("JAI_AT_SKILL_MAX_COUNT", 5);

    /**
     * 单轮 {@code @} 技能预加载正文合计最大字符数。
     * 环境变量 {@code JAI_AT_SKILL_BODY_MAX_CHARS}。
     */
    public static final int AT_SKILL_BODY_MAX_CHARS = intEnv("JAI_AT_SKILL_BODY_MAX_CHARS", 20000);

    /**
     * 技能包内单文件按需读取的最大字节数（{@code read_skills} + {@code paths}）。
     * 环境变量 {@code JAI_SKILL_PACKAGE_FILE_MAX_BYTES}。
     */
    public static final int SKILL_PACKAGE_FILE_MAX_BYTES = intEnv("JAI_SKILL_PACKAGE_FILE_MAX_BYTES", 512_000);

    // ═══════════════════════════════════════════
    //  博查 Web Search
    // ═══════════════════════════════════════════

    /**
     * 博查 API Key（仅服务端；禁止写入仓库）。
     * 环境变量 {@code JAI_BOCHA_API_KEY}，兼容 {@code BOCHA_API_KEY}。
     */
    public static final String BOCHA_API_KEY = firstEnv("JAI_BOCHA_API_KEY", "BOCHA_API_KEY", "");

    /**
     * 博查 API 基址（不含 path）。
     * 环境变量 {@code JAI_BOCHA_BASE_URL}。
     */
    public static final String BOCHA_BASE_URL = env("JAI_BOCHA_BASE_URL", "https://api.bochaai.com");

    /**
     * {@code web_search} 默认返回条数。
     * 环境变量 {@code JAI_WEB_SEARCH_DEFAULT_COUNT}。
     */
    public static final int WEB_SEARCH_DEFAULT_COUNT = intEnv("JAI_WEB_SEARCH_DEFAULT_COUNT", 12);

    /**
     * {@code web_search} HTTP 超时秒数。
     * 环境变量 {@code JAI_WEB_SEARCH_TIMEOUT_SECONDS}。
     */
    public static final int WEB_SEARCH_TIMEOUT_SECONDS = intEnv("JAI_WEB_SEARCH_TIMEOUT_SECONDS", 30);

    /**
     * 对话「联网搜索」默认是否开启（请求未显式传 internet_search 时生效）。
     * 环境变量 {@code JAI_INTERNET_SEARCH_DEFAULT}，默认 {@code true}。
     */
    public static final boolean INTERNET_SEARCH_DEFAULT = boolEnv("JAI_INTERNET_SEARCH_DEFAULT", true);

    // ═══════════════════════════════════════════
    //  工作区文件根目录
    // ═══════════════════════════════════════════

    /**
     * 工作区根目录（相对进程 cwd 或绝对路径）。
     * 工作区：{@code {WORKSPACE_ROOT}/ai_project_dialogue/{projectId}/...}
     * 聊天附件暂存：{@code {WORKSPACE_ROOT}/_upload_tmp/}（D26）
     */
    public static final String WORKSPACE_ROOT = env("JAI_WORKSPACE_ROOT", "workspace");

    // ═══════════════════════════════════════════
    //  上传允许后缀（开发阶段写死；接入公司系统后再改为读库）
    // ═══════════════════════════════════════════

    /**
     * 上传允许后缀（逗号分隔，小写）。
     * 可用环境变量 {@code JAI_UPLOAD_ALLOWED_SUFFIXES} 覆盖。
     */
    public static final String UPLOAD_ALLOWED_SUFFIXES = env(
            "JAI_UPLOAD_ALLOWED_SUFFIXES",
            "doc,docx,xls,xlsx,zip,ppt,pptx,pdf,rar,7z,ofd,odf,txt,sql,html,java,class,py,pyc,jar,jsp,bmp,png,jpg,jpeg,gif,ico,md,json,body");

    /**
     * 聊天上传单文件大小上限（字节）。默认 10MB。
     */
    public static final long UPLOAD_MAX_FILE_BYTES = longEnv("JAI_UPLOAD_MAX_FILE_BYTES", 20L * 1024 * 1024);

    /**
     * 单次上传文件个数上限。
     */
    public static final int UPLOAD_MAX_FILE_COUNT = intEnv("JAI_UPLOAD_MAX_FILE_COUNT", 20);

    /**
     * Agent 工具 {@code upload_file}：单文件大小上限（字节）。默认 200MB；环境变量 {@code JAI_UPLOAD_FILE_TOOL_MAX_BYTES}。
     */
    public static final long UPLOAD_FILE_TOOL_MAX_BYTES =
            longEnv("JAI_UPLOAD_FILE_TOOL_MAX_BYTES", 200L * 1024 * 1024);

    /**
     * Agent 工具 {@code upload_file}：单次请求文件个数上限。默认 0=不限制；{@code JAI_UPLOAD_FILE_TOOL_MAX_COUNT}。
     */
    public static final int UPLOAD_FILE_TOOL_MAX_COUNT = intEnv("JAI_UPLOAD_FILE_TOOL_MAX_COUNT", 20);

    /**
     * Agent 工具 {@code upload_file}：HTTP 超时（秒）。默认 120；{@code JAI_UPLOAD_FILE_TOOL_TIMEOUT_SECONDS}。
     */
    public static final int UPLOAD_FILE_TOOL_TIMEOUT_SECONDS =
            intEnv("JAI_UPLOAD_FILE_TOOL_TIMEOUT_SECONDS", 120);

    /**
     * Agent 工具 {@code http_request}：单次请求等待响应超时（秒）。默认 60。
     * 环境变量 {@code JAI_HTTP_REQUEST_TOOL_TIMEOUT_SECONDS}；调用方可再传 {@code timeout_seconds} 覆盖本默认。
     */
    public static final int HTTP_REQUEST_TOOL_TIMEOUT_SECONDS =
            intEnv("JAI_HTTP_REQUEST_TOOL_TIMEOUT_SECONDS", 60);

    /**
     * Agent 工具 {@code http_request}：TCP/TLS 建连超时（秒）。默认 15。
     * 环境变量 {@code JAI_HTTP_REQUEST_TOOL_CONNECT_TIMEOUT_SECONDS}；与请求超时分离。
     */
    public static final int HTTP_REQUEST_TOOL_CONNECT_TIMEOUT_SECONDS =
            intEnv("JAI_HTTP_REQUEST_TOOL_CONNECT_TIMEOUT_SECONDS", 15);

    /**
     * {@code http_request} 响应落盘阈值（字符）：超过则由该工具写工作区并回短引用。
     * 优先 {@code JAI_HTTP_SPILL_THRESHOLD_CHARS}；未设时回退旧名 {@code JAI_HTTP_REQUEST_TOOL_MAX_RESPONSE_CHARS}；默认 10000。
     */
    public static final int HTTP_SPILL_THRESHOLD_CHARS = firstIntEnv(
            "JAI_HTTP_SPILL_THRESHOLD_CHARS",
            "JAI_HTTP_REQUEST_TOOL_MAX_RESPONSE_CHARS",
            30000);

    /**
     * @deprecated 已合并为 {@link #HTTP_SPILL_THRESHOLD_CHARS}；保留别名以免旧代码编译失败。
     */
    @Deprecated
    public static final int HTTP_REQUEST_TOOL_MAX_RESPONSE_CHARS = HTTP_SPILL_THRESHOLD_CHARS;

    /**
     * {@code http_request} 单次允许落盘的最大字节数；超过则失败（不落半截）。默认 20MB。
     * 环境变量 {@code JAI_HTTP_SPILL_MAX_BYTES}。
     */
    public static final long HTTP_SPILL_MAX_BYTES =
            longEnv("JAI_HTTP_SPILL_MAX_BYTES", 20L * 1024 * 1024);

    /**
     * HTTP spill 文件 TTL（小时）。默认 168（7 天）。{@code JAI_HTTP_SPILL_TTL_HOURS}。
     */
    public static final int HTTP_SPILL_TTL_HOURS = intEnv("JAI_HTTP_SPILL_TTL_HOURS", 168);

    /**
     * Spill GC 扫描间隔（分钟）。默认 60。{@code JAI_HTTP_SPILL_GC_INTERVAL_MINUTES}。
     */
    public static final int HTTP_SPILL_GC_INTERVAL_MINUTES =
            intEnv("JAI_HTTP_SPILL_GC_INTERVAL_MINUTES", 60);

    /**
     * {@code read_file} / {@code read_files} 单次返回最大字符数。默认 10000。
     * 环境变量 {@code JAI_WORKSPACE_READ_MAX_CHARS}。
     */
    public static final int WORKSPACE_READ_MAX_CHARS = intEnv("JAI_WORKSPACE_READ_MAX_CHARS", 10000);

    /**
     * {@code query_json_file} 单次返回最大字符数。默认 10000。
     * 环境变量 {@code JAI_QUERY_JSON_FILE_MAX_CHARS}。
     */
    public static final int QUERY_JSON_FILE_MAX_CHARS = intEnv("JAI_QUERY_JSON_FILE_MAX_CHARS", 10000);

    /**
     * 本轮附件 / {@code @} 文件注入总字符上限（清单 + 短预览）。超出截断预览。
     * 环境变量 {@code JAI_ATTACH_INJECT_MAX_CHARS}，默认 20000。
     */
    public static final int ATTACH_INJECT_MAX_CHARS = intEnv("JAI_ATTACH_INJECT_MAX_CHARS", 20000);

    /**
     * 多附件注入时单文件短预览上限（再与总预算均分取更小）。
     * 环境变量 {@code JAI_ATTACH_INJECT_PREVIEW_PER_FILE}，默认 500。
     */
    public static final int ATTACH_INJECT_PREVIEW_PER_FILE =
            intEnv("JAI_ATTACH_INJECT_PREVIEW_PER_FILE", 500);

    /**
     * 挂附件 / @文件后是否自动写入 jai_corpus 语料。默认 true。
     * 环境变量 {@code JAI_CORPUS_AUTO_DIGEST}。
     */
    public static final boolean CORPUS_AUTO_DIGEST = boolEnv("JAI_CORPUS_AUTO_DIGEST", true);

    /**
     * 本轮是否自动挂载 digest_workspace_files（平台语料工具）。默认 true。
     * 环境变量 {@code JAI_CORPUS_DIGEST_TOOL_MOUNT}。
     */
    public static final boolean CORPUS_DIGEST_TOOL_MOUNT = boolEnv("JAI_CORPUS_DIGEST_TOOL_MOUNT", true);

    /**
     * corpus summary 导读字符数。默认 1500。
     * 环境变量 {@code JAI_CORPUS_SUMMARY_LEAD_CHARS}。
     */
    public static final int CORPUS_SUMMARY_LEAD_CHARS = intEnv("JAI_CORPUS_SUMMARY_LEAD_CHARS", 1500);

    /**
     * corpus summary 启发式目录最多行数。默认 40。
     * 环境变量 {@code JAI_CORPUS_TOC_MAX_LINES}。
     */
    public static final int CORPUS_TOC_MAX_LINES = intEnv("JAI_CORPUS_TOC_MAX_LINES", 40);

    /**
     * 本地抽字过短时是否启用 DashScope OCR（扫描件 PDF）。默认 true。
     * 环境变量 {@code JAI_OCR_ENABLED}。
     */
    public static final boolean OCR_ENABLED = boolEnv("JAI_OCR_ENABLED", true);

    /**
     * OCR 模型名。默认 {@code qwen-vl-ocr}。环境变量 {@code JAI_OCR_MODEL}。
     */
    public static final String OCR_MODEL = env("JAI_OCR_MODEL", "qwen-vl-ocr");

    /**
     * 本地抽取文本短于该字符数则尝试 OCR。默认 80。
     * 环境变量 {@code JAI_OCR_MIN_TEXT_CHARS}。
     */
    public static final int OCR_MIN_TEXT_CHARS = intEnv("JAI_OCR_MIN_TEXT_CHARS", 80);

    /**
     * 单份 PDF 最多 OCR 页数。默认 40。环境变量 {@code JAI_OCR_MAX_PAGES}。
     */
    public static final int OCR_MAX_PAGES = intEnv("JAI_OCR_MAX_PAGES", 80);

    /**
     * PDF 渲染 DPI。默认 144。环境变量 {@code JAI_OCR_RENDER_DPI}。
     */
    public static final int OCR_RENDER_DPI = intEnv("JAI_OCR_RENDER_DPI", 144);

    /**
     * OCR 页图最长边像素（过大则等比缩小）。默认 2048。
     * 环境变量 {@code JAI_OCR_MAX_IMAGE_EDGE}。
     * <p>
     * 扫描件 PDF 页面尺寸可能极大，PNG base64 易超 DashScope ~28MB 字符串上限。
     */
    public static final int OCR_MAX_IMAGE_EDGE = intEnv("JAI_OCR_MAX_IMAGE_EDGE", 2048);

    /**
     * OCR 页图 JPEG 质量 1–100。默认 72。环境变量 {@code JAI_OCR_JPEG_QUALITY}。
     */
    public static final int OCR_JPEG_QUALITY = intEnv("JAI_OCR_JPEG_QUALITY", 72);

    /**
     * 单页 OCR data-url（含 base64）最大字符数。默认 12_000_000（低于服务端约 28MB 上限）。
     * 环境变量 {@code JAI_OCR_MAX_DATA_URL_CHARS}。
     */
    public static final int OCR_MAX_DATA_URL_CHARS = intEnv("JAI_OCR_MAX_DATA_URL_CHARS", 12_000_000);

    /**
     * 单页 OCR HTTP 超时秒数。默认 120。环境变量 {@code JAI_OCR_TIMEOUT_SECONDS}。
     */
    public static final int OCR_TIMEOUT_SECONDS = intEnv("JAI_OCR_TIMEOUT_SECONDS", 120);

    // ═══════════════════════════════════════════
    //  MCP Client（官方 SDK · 规格 2025-11-25）
    // ═══════════════════════════════════════════

    /**
     * MCP 出站请求超时秒数（initialize / tools/list / tools/call）。
     * 环境变量 {@code JAI_MCP_REQUEST_TIMEOUT_SECONDS}，默认 30。
     */
    public static final int MCP_REQUEST_TIMEOUT_SECONDS = intEnv("JAI_MCP_REQUEST_TIMEOUT_SECONDS", 30);

    /**
     * MCP HTTP 连接超时秒数。
     * 环境变量 {@code JAI_MCP_CONNECT_TIMEOUT_SECONDS}，默认 10。
     */
    public static final int MCP_CONNECT_TIMEOUT_SECONDS = intEnv("JAI_MCP_CONNECT_TIMEOUT_SECONDS", 10);

    /**
     * Client 声明的协议版本偏好（initialize 协商起点）。
     * 固定 Current；兼容接受集由官方 SDK transport 默认列表覆盖。
     */
    public static final String MCP_PROTOCOL_VERSION_PREFERRED = "2025-11-25";

    /**
     * MCP OAuth 对外基址（回调与 CIMD client_id URL 的 origin）。
     * 例：{@code https://app.example.com}；本地可用 {@code http://127.0.0.1:8080}。
     * 空则拒绝发起 OAuth（需显式配置）。环境变量 {@code JAI_MCP_OAUTH_PUBLIC_BASE_URL}。
     */
    public static final String MCP_OAUTH_PUBLIC_BASE_URL = env("JAI_MCP_OAUTH_PUBLIC_BASE_URL", "");

    /** OAuth 授权完成回调路径（相对基址）。 */
    public static final String MCP_OAUTH_CALLBACK_PATH = env("JAI_MCP_OAUTH_CALLBACK_PATH", "/api/mcp/oauth/callback");

    /** CIMD 客户端元数据路径（相对基址）；client_id = 基址 + 本路径。 */
    public static final String MCP_OAUTH_CLIENT_METADATA_PATH =
            env("JAI_MCP_OAUTH_CLIENT_METADATA_PATH", "/oauth/mcp-client-metadata.json");

    /** 授权成功后浏览器回跳的前端路径（相对前端 origin，或绝对 URL）。 */
    public static final String MCP_OAUTH_FRONTEND_RETURN_PATH =
            env("JAI_MCP_OAUTH_FRONTEND_RETURN_PATH", "/?mcp_oauth=1");

    /** PKCE pending 状态 Redis TTL 秒。 */
    public static final int MCP_OAUTH_PENDING_TTL_SECONDS = intEnv("JAI_MCP_OAUTH_PENDING_TTL_SECONDS", 600);

    /**
     * 渐进发现：假定上下文窗口 token 数（用于百分比阈值）。
     * 环境变量 {@code JAI_MCP_CONTEXT_WINDOW_TOKENS}，默认 128000。
     * 依据：Client Best Practices 建议工具定义约占窗口 1%–5% 时切换。
     */
    public static final int MCP_CONTEXT_WINDOW_TOKENS = intEnv("JAI_MCP_CONTEXT_WINDOW_TOKENS", 128_000);

    /**
     * 渐进发现切换百分比（1–5 建议区间；默认 3）。
     * 估算：schema 字符数 > percent/100 * windowTokens * 4。
     */
    public static final int MCP_PROGRESSIVE_DISCOVERY_PERCENT = intEnv("JAI_MCP_PROGRESSIVE_DISCOVERY_PERCENT", 3);

    /**
     * 渐进发现：工具个数硬上限（超过则切换，即使字符未超）。
     * 环境变量 {@code JAI_MCP_PROGRESSIVE_MAX_TOOLS}，默认 40。
     */
    public static final int MCP_PROGRESSIVE_MAX_TOOLS = intEnv("JAI_MCP_PROGRESSIVE_MAX_TOOLS", 40);

    /**
     * 渐进发现：schema 字符硬上限（0=仅用百分比推算）。
     * 环境变量 {@code JAI_MCP_PROGRESSIVE_MAX_SCHEMA_CHARS}。
     */
    public static final int MCP_PROGRESSIVE_MAX_SCHEMA_CHARS = intEnv("JAI_MCP_PROGRESSIVE_MAX_SCHEMA_CHARS", 0);

    /**
     * 计算渐进发现字符阈值（实测可调）。
     */
    public static int mcpProgressiveSchemaCharThreshold() {
        if (MCP_PROGRESSIVE_MAX_SCHEMA_CHARS > 0) {
            return MCP_PROGRESSIVE_MAX_SCHEMA_CHARS;
        }
        int pct = Math.max(1, Math.min(20, MCP_PROGRESSIVE_DISCOVERY_PERCENT));
        int window = Math.max(8_000, MCP_CONTEXT_WINDOW_TOKENS);
        // ~4 chars/token 粗估（官方用窗口占比，非精确 tokenizer）
        return (int) ((long) window * pct / 100L * 4L);
    }

    /**
     * Host 是否声明 roots 能力（仅暴露当前会话项目工作区，不越权）。
     * 环境变量 {@code JAI_MCP_ROOTS_ENABLED}，默认 true。
     */
    public static final boolean MCP_ROOTS_ENABLED = boolEnv("JAI_MCP_ROOTS_ENABLED", true);

    /**
     * Host 是否声明 sampling 能力（Server→Client {@code sampling/createMessage}）。
     * 环境变量 {@code JAI_MCP_SAMPLING_ENABLED}，默认 true。
     */
    public static final boolean MCP_SAMPLING_ENABLED = boolEnv("JAI_MCP_SAMPLING_ENABLED", true);

    /**
     * Sampling 人机确认超时（毫秒）；默认复用 ask_user 超时。
     * 环境变量 {@code JAI_MCP_SAMPLING_TIMEOUT_MS}。
     */
    public static final long MCP_SAMPLING_TIMEOUT_MS = longEnv("JAI_MCP_SAMPLING_TIMEOUT_MS", ASK_USER_TIMEOUT_MS);

    // ── 环境变量读取辅助方法 ──

    private static String env(String key, String defaultValue) {
        String value = System.getenv(key);
        return value != null && !value.isEmpty() ? value : defaultValue;
    }

    /** 按顺序取第一个非空环境变量，否则 defaultValue */
    private static String firstEnv(String key1, String key2, String defaultValue) {
        String v1 = System.getenv(key1);
        if (v1 != null && !v1.isEmpty()) {
            return v1;
        }
        String v2 = System.getenv(key2);
        if (v2 != null && !v2.isEmpty()) {
            return v2;
        }
        return defaultValue;
    }

    private static boolean boolEnv(String key, boolean defaultValue) {
        String value = System.getenv(key);
        if (value == null || value.isEmpty()) {
            return defaultValue;
        }
        return "1".equals(value) || "true".equalsIgnoreCase(value) || "yes".equalsIgnoreCase(value);
    }

    private static int intEnv(String key, int defaultValue) {
        String value = System.getenv(key);
        if (value != null && !value.isEmpty()) {
            try { return Integer.parseInt(value); }
            catch (NumberFormatException ignored) {}
        }
        return defaultValue;
    }

    /** 按顺序取第一个可解析的整型环境变量 */
    private static int firstIntEnv(String key1, String key2, int defaultValue) {
        String v1 = System.getenv(key1);
        if (v1 != null && !v1.isEmpty()) {
            try {
                return Integer.parseInt(v1.trim());
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        String v2 = System.getenv(key2);
        if (v2 != null && !v2.isEmpty()) {
            try {
                return Integer.parseInt(v2.trim());
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        return defaultValue;
    }

    private static long longEnv(String key, long defaultValue) {
        String value = System.getenv(key);
        if (value != null && !value.isEmpty()) {
            try { return Long.parseLong(value); }
            catch (NumberFormatException ignored) {}
        }
        return defaultValue;
    }

    private static double doubleEnv(String key, double defaultValue) {
        String value = System.getenv(key);
        if (value != null && !value.isEmpty()) {
            try { return Double.parseDouble(value); }
            catch (NumberFormatException ignored) {}
        }
        return defaultValue;
    }
}

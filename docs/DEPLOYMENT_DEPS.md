# 部署与外部依赖清单

> 部署前必读。记录本项目运行所需的环境、工具、外部服务，避免上线遗漏。  
> 最后更新：2026-07-20

---

## 一、构建工具

| 工具 | 版本要求           | 路径 / 说明 |
|------|----------------|-------------|
| **JDK** | 11+            | `maven.compiler.source/target=17` |
| **Maven** | 3.x（IDEA 内置即可） | `/Applications/IntelliJ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn` |
| **Node.js** | 18+ 推荐（20 已验证） | 前端 build 需要 |
| **npm** | 随 Node         | `frontend/` 目录 |

### 常用命令

```bash
# 后端编译打包（项目根目录）
/Applications/IntelliJ\ IDEA.app/Contents/plugins/maven/lib/maven3/bin/mvn clean package -DskipTests

# 启动后端（IDEA 运行 AgentDemo 或）
mvn exec:java -Dexec.mainClass=com.magicai.demo.AgentDemo

# 前端构建（产物自动复制到仓库根 frontend/；OpenSSL 兼容已写进 package.json scripts）
cd frontend && npm run build
```


## 二、环境变量（IDEA / 部署必配）

| 变量名 | 必填 | 说明 |
|--------|------|------|
| `JAI_LLM_API_KEY` / `DASHSCOPE_API_KEY` | **是** | 阿里云 DashScope |
| `JAI_LLM_BASE_URL` | 否 | 默认 `https://dashscope.aliyuncs.com/compatible-mode/v1` |
| `JAI_LLM_MODEL` | 否 | 默认见 `Config` |
| `JAI_LLM_TIMEOUT_SECONDS` | 否 | 默认 600 |
| `OPENAI_API_KEY` | 否 | 图像生成回退 / 多模型 |
| `DEEPSEEK_API_KEY` / `ANTHROPIC_API_KEY` | 否 | 多提供商扩展 |
| `JAI_HTTP_PORT` | 否 | 后端端口，默认见 `Config.java` |
| `JAI_DB_URL` | **是** | JDBC URL，默认见 `Config`（主机可改） |
| `JAI_DB_USER` | 否 | 默认 `root` |
| `JAI_DB_PASS` | **是** | 数据库密码；**禁止写入仓库**；仓库默认空；IDEA Environment 必配 |
| `JAI_UPLOAD_FILE_TOOL_MAX_BYTES` | 否 | Agent `upload_file` 单文件上限，默认 200MB |
| `JAI_UPLOAD_FILE_TOOL_MAX_COUNT` | 否 | Agent `upload_file` 单次文件数上限，默认 0=不限 |
| `JAI_UPLOAD_FILE_TOOL_TIMEOUT_SECONDS` | 否 | Agent `upload_file` 超时秒数，默认 120 |
| `JAI_HTTP_REQUEST_TOOL_TIMEOUT_SECONDS` | 否 | Agent `http_request` 请求超时秒数，默认 60 |
| `JAI_HTTP_REQUEST_TOOL_CONNECT_TIMEOUT_SECONDS` | 否 | Agent `http_request` 连接超时秒数，默认 15 |
| `JAI_HTTP_SPILL_THRESHOLD_CHARS` | 否 | `http_request` 响应超过该字符数则落盘+短引用，默认 10000；旧名 `JAI_HTTP_REQUEST_TOOL_MAX_RESPONSE_CHARS` 仍可作别名 |
| `JAI_HTTP_REQUEST_TOOL_MAX_RESPONSE_CHARS` | 否 | **已废弃语义（截断）**；未设 `JAI_HTTP_SPILL_THRESHOLD_CHARS` 时回退作阈值别名 |
| `JAI_HTTP_SPILL_MAX_BYTES` | 否 | `http_request` 单次允许落盘最大字节，默认 20MB；超限失败 |
| `JAI_HTTP_SPILL_TTL_HOURS` | 否 | HTTP spill 文件 TTL 小时，默认 168（7 天） |
| `JAI_HTTP_SPILL_GC_INTERVAL_MINUTES` | 否 | spill GC 间隔分钟，默认 60；启动补跑；清理 `jai_spill/http`（兼清历史 `jai_spill/tool` 残留）及无主 `.body` |
| `JAI_BOCHA_API_KEY` / `BOCHA_API_KEY` | 联网搜索 | 博查 Web Search API Key；**禁止写入仓库**；未配置时 `web_search` 返回明确错误 |
| `JAI_BOCHA_BASE_URL` | 否 | 默认 `https://api.bochaai.com` |
| `JAI_WEB_SEARCH_DEFAULT_COUNT` | 否 | `web_search` 默认条数，默认 12 |
| `JAI_WEB_SEARCH_TIMEOUT_SECONDS` | 否 | `web_search` 超时秒数，默认 30 |
| `JAI_INTERNET_SEARCH_DEFAULT` | 否 | 对话「联网搜索」默认是否开启；默认 `true`。请求未传 `internet_search` 时用此值；前端默认勾选对齐 `VUE_APP_INTERNET_SEARCH_DEFAULT` |
| `JAI_WORKSPACE_READ_MAX_CHARS` | 否 | `read_file` 单次返回字符上限，默认 10000 |
| `JAI_ATTACH_INJECT_MAX_CHARS` | 否 | 本轮附件注入总字符上限（清单+短预览），默认 20000 |
| `JAI_ATTACH_INJECT_PREVIEW_PER_FILE` | 否 | 多附件单文件短预览上限（再与总预算均分取更小），默认 500 |
| `JAI_CORPUS_AUTO_DIGEST` | 否 | 挂附件后是否自动写入 `jai_corpus` 语料，默认 `true` |
| `JAI_CORPUS_DIGEST_TOOL_MOUNT` | 否 | 本轮是否挂载 `digest_workspace_files`，默认 `true` |
| `JAI_CORPUS_SUMMARY_LEAD_CHARS` | 否 | corpus `summary.md` 导读字符数，默认 1500 |
| `JAI_CORPUS_TOC_MAX_LINES` | 否 | corpus 启发式目录最多行数，默认 40 |
| `JAI_OCR_ENABLED` | 否 | PDF 本地抽字过短时是否走 DashScope OCR，默认 `true` |
| `JAI_OCR_MODEL` | 否 | OCR 模型，默认 `qwen-vl-ocr`（用现有 `DASHSCOPE_API_KEY` / `JAI_LLM_API_KEY`） |
| `JAI_OCR_MIN_TEXT_CHARS` | 否 | 本地抽字短于该值则 OCR，默认 80 |
| `JAI_OCR_MAX_PAGES` | 否 | 单 PDF 最多 OCR 页数，默认 40 |
| `JAI_OCR_RENDER_DPI` | 否 | PDF 渲染 DPI，默认 144 |
| `JAI_OCR_MAX_IMAGE_EDGE` | 否 | OCR 页图最长边像素，默认 2048（防单页 base64 超 DashScope ~28MB） |
| `JAI_OCR_JPEG_QUALITY` | 否 | OCR 页图 JPEG 质量 1–100，默认 72 |
| `JAI_OCR_MAX_DATA_URL_CHARS` | 否 | 单页 data-url 最大字符，默认 12000000 |
| `JAI_OCR_TIMEOUT_SECONDS` | 否 | 单页 OCR 超时秒，默认 120 |
| `JAI_QUERY_JSON_FILE_MAX_CHARS` | 否 | `query_json_file` 单次返回字符上限，默认 10000 |
| `JAI_REDIS_HOST` | **鉴权必需** | Redis 主机，默认 `127.0.0.1` |
| `JAI_REDIS_PORT` | 否 | 默认 `6379` |
| `JAI_REDIS_PASSWORD` 或 `REDIS_PASSWD` | **鉴权必需（若 Redis 开了密码）** | Redis 密码；仓库默认空；**勿写入仓库** |
| `JAI_REDIS_DB` | 否 | 默认 `0` |
| `JAI_REDIS_KEY_PREFIX` | 否 | 默认 `jai:` |
| `JAI_AUTH_COOKIE_NAME` | 否 | 默认 `JAISESSIONID`（HttpOnly） |
| `JAI_AUTH_COOKIE_SECURE` | 生产 HTTPS | 默认 `false`；生产设 `true` |
| `JAI_AUTH_COOKIE_SAME_SITE` | 否 | 默认 `Lax` |
| `JAI_AUTH_SESSION_TTL_SECONDS` | 否 | 会话 TTL，默认 86400 |
| `JAI_AUTH_LOGIN_MAX_FAILURES` | 否 | 失败锁定阈值，默认 5 |
| `JAI_AUTH_LOGIN_LOCK_SECONDS` | 否 | 锁定秒数，默认 900 |
| `JAI_AUTH_LOGIN_RATE_LIMIT_PER_MINUTE` | 否 | 同 IP 每分钟登录上限，默认 30 |
| `JAI_AUTH_ALLOW_REGISTER` | 否 | 自助注册开关，**默认 `true`（与 Config 一致）**；生产可设 `false` |
| `JAI_MAIL_HOST` | 注册发信 | 默认 `smtp.exmail.qq.com` |
| `JAI_MAIL_PORT` | 否 | 默认 `465` |
| `JAI_MAIL_USER` | 注册发信 | 默认发件账号（见 Config） |
| `JAI_MAIL_PASSWORD` | **发信必需** | SMTP 密码/授权码；**禁止写入仓库** |
| `JAI_MAIL_FROM_NAME` | 否 | 发件人显示名 |
| `JAI_MAIL_SSL_ENABLE` | 否 | 默认 `true` |
| `JAI_MAIL_STARTTLS_ENABLE` | 否 | 默认 `true` |
| `JAI_AUTH_CAPTCHA_TTL_SECONDS` | 否 | 页面验证码 TTL，默认 300 |
| `JAI_AUTH_EMAIL_OTP_TTL_SECONDS` | 否 | 邮箱 OTP TTL，默认 600 |
| `JAI_CORS_ALLOWED_ORIGINS` | 前后端分离时 | 逗号分隔 Origin；空=不启用 CORS |

> **密钥卫生**：`application.yml` / `Config.java` 中 DB、Redis 密码默认值为**空**；本地/生产一律用环境变量注入，禁止把明文密码提交进仓。

### Redis（登录鉴权必需）

- **用途**：会话、登录失败计数、锁定、限流。Redis 不可用时需鉴权请求 **失败关闭（401）**。
- **安装（macOS）**：`brew install redis && brew services start redis`
- **探测**：`redis-cli -h <host> -a <密码> ping` → `PONG`（或本机客户端等价命令）
- **IDEA 运行**：在 Run Configuration 的 Environment 里配置：
  - `REDIS_PASSWD` 或 `JAI_REDIS_PASSWORD`
  - `JAI_MAIL_PASSWORD`（发注册/找回密码验证码）
  - 自助注册：代码默认 `true`；生产建议显式 `JAI_AUTH_ALLOW_REGISTER=false`
- **超管种子**：执行 `db/init.sql` 中 `sys_user` 段；列 `password` 存 **BCrypt** 哈希，非明文。部署前必须将 `admin` 的 `password` 替换为自有的 BCrypt 哈希并改密，禁止使用公开口令。
- **密码算法**：Spring `BCryptPasswordEncoder`（`SecurityConfig`）；登录比对在 `AuthService`。不是非对称加密。
- **注册防刷**：发信前算术验证码；邮箱 OTP；同 IP/邮箱/全局限流（见 `Config.AUTH_*`）。

**HTTPS**：生产须反向代理 HTTPS，并设 `JAI_AUTH_COOKIE_SECURE=true`。

### 鉴权策略备忘

| 项 | 做法 |
|----|---------|
| **CSRF** | 禁用 Spring CSRF Token；对策为 **HttpOnly Cookie + SameSite=Lax**（生产加 Secure）。前后端同站部署为主；跨站勿开 Cookie 凭据。 |
| **多端登录** | 允许同一用户多会话（`auth:user-sessions` SET）；**改密 / 禁用 / 删用户 / 重置密码** 踢光全部会话。 |
| **聊天鉴权** | 业务通道为 **SSE `/api/chat` + Cookie**；前端遗留 Magic WebSocket 客户端**不作为本后端鉴权通道**。 |
| permitAll 白名单 | 仅：`POST /api/auth/login|logout|register|register/send-code|forgot-password/send-code|forgot-password/reset`，`GET /api/auth/health|captcha|register-enabled`，静态前端资源，**以及** `GET /api/mcp/oauth/callback`、`GET /oauth/mcp-client-metadata.json`（MCP OAuth）。其余默认 `authenticated`；`/api/admin/**`（除 employees）与 MCP/技能写接口需登录。`/api/users/**` 当前任意登录用户可访问。 |
| **反向代理** | 正确转发 `Host` / `X-Forwarded-*`；生产终止 TLS 后设 Cookie Secure。 |
| **密钥** | DB/Redis/邮件密码**仅环境变量**，仓库默认空。 |

---

## 三、运行时本地依赖（可选 / 按功能）

| 依赖 | 用途 | 本项目策略 | 安装方式 |
|------|------|-----------|---------|
| **Python 3** | `run_python_snippet` 数据分析 | **默认 direct**：本机 Python 在 `workspace/` 执行；需 `pandas`/`openpyxl` | 见下方「Python 双解释器」 |
| **pdftotext** | PDF 文本提取回退 | 已有 PDFBox，此项可选 | `brew install poppler` |
| **Apache POI scratchpad** | `.doc` / `.ppt` 旧格式抽文本（D26） | Maven：`poi-scratchpad:5.3.0`（与 poi/poi-ooxml 同版本） | 随 `mvn` 依赖拉取 |
| **skillhub CLI** | `install_skills` / `find_skills` | 按 slug 安装 | `skillhub` 在 PATH |
| **clawhub CLI** | `install_skills` provider=clawhub | `clawhub install <slug>` | `npm i -g clawhub` 或原版安装方式 |
| **npx + skills** | `install_skills` provider=npx | `npx -y skills add owner/repo` | Node.js 18+，`npx` 在 PATH |

- **PPT → PPTX**：只用浏览器 `html2pptx` 导出（与超级麦吉一致），**禁止**后端 Playwright 转 pptx。

### Python 双解释器（macOS 常见）

终端里 `pip install pandas` 可能装到 `/Library/Frameworks/Python.framework/.../python3`，而后端 JVM 默认 PATH 下的 `python3` 可能是 `/usr/bin/python3`（**没有 pandas**）。

1. **自动探测（已实现）**：启动时 `PythonCommandResolver` 会优先选用能 `import pandas` 的解释器。  
2. **手动指定（推荐生产）**：启动后端前设置  
   `export JAI_PYTHON_COMMAND=/Library/Frameworks/Python.framework/Versions/3.9/bin/python3`  
3. **或给系统 python 也装一份**：`/usr/bin/python3 -m pip install pandas openpyxl`（可能需 `--user`）。

报告底部出现「系统自动兜底生成」= 当时 Agent 没跑完 Python+HTML，**不是**当前 pandas 状态的实时检测；修好 Python 后需**重新发起分析**生成新报告。

---

## 四、外部网络服务

| 服务 | 用途 | 是否必需 |
|------|------|---------|
| **阿里云 DashScope** | LLM 对话、可选万相生图 | **必需** |
| **file.geojson.cn** | `download_dashboard_maps` 地图 GeoJSON | 看板含地图卡时需要 | 需外网 |
| **Bing / 搜索 API** | `web_search` | 视 `WebSearchExecutor` 实现 |
| **Magic 技能市场 API** | `install_skills` provider=market | 真接 skillhub 时需要平台 URL/SDK |
| **SkillHub 社区** | provider=skillhub | 需 CLI + 网络；**按 slug 搜索安装，非无脑全量** |
| **GitHub** | provider=github 安装技能 | 公开仓库，需网络 |
| **MCP 远程服务器** | 用户自行添加的 HTTP/Stdio MCP | 按配置 |

---

## 五、Java 依赖（Maven，见 pom.xml）

| 包 | 用途 |
|----|------|
| spring-boot-starter-security | 鉴权 |
| spring-boot-starter-data-redis | 会话 / 限流 |
| MySQL + Druid + MyBatis | 业务库 |
| Logback + SLF4J | 日志 |
| Apache PDFBox | PDF 解析 |
| Apache POI | DOCX/XLSX |
| Jsoup | HTML 解析 |
| Flexmark | HTML→Markdown |
| **io.modelcontextprotocol.sdk:mcp:2.0.0** | **官方 MCP Java SDK（MIT）**；捆绑 `mcp-core` + `mcp-json-jackson3`；对齐协议 Current `2025-11-25`（Streamable HTTP / stdio Client）。Gate 0 探针：与本仓库 Spring Boot 4 + `tools.jackson`（Jackson 3）兼容，编译通过。依据：https://github.com/modelcontextprotocol/java-sdk 、Maven Central `2.0.0` |

### MCP SDK 选用结论（Gate 0 · 2026-07-28）

| 项 | 结论 |
|----|------|
| 选用 | **官方 SDK**，不自研协议栈（用户裁定：有三方绝不造轮子） |
| 版本 | `io.modelcontextprotocol.sdk:mcp:2.0.0` |
| 许可证 | MIT（SDK POM / README） |
| Jackson | SDK 使用 `mcp-json-jackson3`，与 Boot 4 / `tools.jackson` 一致 |
| 协议 | Transport 默认支持版本含 `2024-11-05`…`2025-11-25`；本仓库偏好 `2025-11-25` |
| 硬冲突 | **无**（`mvn compile` 已过） |

### MCP OAuth（Phase 4 · 2026-07-28）

| 环境变量 | 说明 |
|----------|------|
| `JAI_MCP_OAUTH_PUBLIC_BASE_URL` | **必填**才能发起 OAuth。对外可访问基址，如 `https://app.example.com` 或本地 `http://127.0.0.1:8080`。用于回调 URL 与 CIMD `client_id` |
| `JAI_MCP_OAUTH_CALLBACK_PATH` | 默认 `/api/mcp/oauth/callback`（SecurityConfig 已 permitAll） |
| `JAI_MCP_OAUTH_CLIENT_METADATA_PATH` | 默认 `/oauth/mcp-client-metadata.json`（CIMD，permitAll） |
| `JAI_MCP_OAUTH_FRONTEND_RETURN_PATH` | 授权完成后浏览器回跳，默认 `/?mcp_oauth=1` |
| `JAI_MCP_OAUTH_PENDING_TTL_SECONDS` | PKCE state Redis TTL，默认 600 |

依据：MCP Authorization `2025-11-25`（RFC9728 PRM、RFC8707 resource、PKCE S256、CIMD 优先 / DCR 兼容）。Token 存表 `ai_mcp_oauth_token`，**禁止**进入模型 messages / tool 结果。

### MCP 渐进发现（Phase 5 · 2026-07-28）

| 环境变量 | 说明 |
|----------|------|
| `JAI_MCP_CONTEXT_WINDOW_TOKENS` | 假定上下文窗口 token，默认 `128000`（用于百分比阈值） |
| `JAI_MCP_PROGRESSIVE_DISCOVERY_PERCENT` | 工具 schema 占比阈值，默认 `3`（官方建议约 1%–5%） |
| `JAI_MCP_PROGRESSIVE_MAX_TOOLS` | 工具个数硬上限，默认 `40`（超则渐进，即使字符未超） |
| `JAI_MCP_PROGRESSIVE_MAX_SCHEMA_CHARS` | 字符硬上限；`0`（默认）= 仅用 `percent × window × 4` 推算 |

依据：[Client Best Practices — Progressive Tool Discovery](https://modelcontextprotocol.io/docs/develop/clients/client-best-practices)。少工具直挂 `mcp__server__tool`；多工具仅挂 `mcp_search_tools` / `mcp_inspect_tool` / `mcp_call_tool`（TurnToolSource，不进 Registry）。

### MCP Sampling / Roots（Phase 6 · 2026-07-28）

| 环境变量 | 说明 |
|----------|------|
| `JAI_MCP_ROOTS_ENABLED` | Host 是否声明 roots，默认 `true`。仅暴露当前会话 `projectId` 工作区 `file://`，禁越权 |
| `JAI_MCP_SAMPLING_ENABLED` | Host 是否声明 sampling，默认 `true` |
| `JAI_MCP_SAMPLING_TIMEOUT_MS` | Sampling 人机确认超时；默认与 `JAI_ASK_USER_TIMEOUT_MS` 相同 |

依据：[Sampling](https://modelcontextprotocol.io/specification/2025-11-25/client/sampling)、[Roots](https://modelcontextprotocol.io/specification/2025-11-25/client/roots)。用户拒绝 sampling → JSON-RPC `code=-1`。不声明 `sampling.tools`（官方 Java SDK 2.0.0 无 tools 字段；有 tools 需求再升级 SDK）。

## 六、前端依赖（npm，见 frontend/package.json）

| 包 | 用途 |
|----|------|
| Vue 2.6 + Vue Router + Vuex | UI 框架 |
| Element UI | 组件库 |
| TipTap | 富文本 |
| marked | Markdown |
| 本地 `packages/html2pptx` | 浏览器 PPTX 导出 |

**Build 注意**：须在 `frontend/` 目录执行 `npm run dev` / `npm run build`（仓库根目录没有 `dev` 脚本）。Node 20 + 旧 Webpack4 的 md4 问题已在 `vue.config.js` 用 sha256 兼容，无需手加 `NODE_OPTIONS`。

---

## 七、磁盘目录（运行后生成）

| 路径 | 说明 |
|------|------|
| `workspace/` | Agent 工作区、项目文件（`ai_project_dialogue/{projectId}/`） |
| `workspace/_upload_tmp/` | 聊天附件发送前暂存（D26；绑定后删除） |
| `docs/skills/` | 内置技能（24 个） |
| `.workspace/.magic/skills/` | 用户安装的技能 |
| `agents/` | `.agent` 定义 |
| `workspace/mcp_servers.json` | MCP 配置持久化 |
| `workspace/logs/prompt_dump_*.txt` | Prompt 调试快照 |

---

## 八、`scripts/` 目录（常驻工具，勿整目录删除）

> 最后更新：2026-07-25

`scripts/` **不是**临时垃圾箱，不能整目录删。只保留**可复用的运维/工具脚本**；一次性自测脚本测完必须删掉。

| 文件 | 用途 |
|------|------|
| `convert_slides_to_pptx.py` | HTML 幻灯片目录 → PPTX（Python + Playwright + python-pptx） |
| `verify_http_spill_e2e.py` | HTTP 大响应落盘 E2E：每次新建对话，校验 spill→再取必须真实调工具 |

说明：旧版 `use_browser`（`browser-runner.js` / `setup-browser.sh` 等）与 `verify-prompt.sh` 已随 magicai 路径移除，勿再恢复除非产品重新接入浏览器 Agent 工具。

`frontend/scripts/` 同理：只留长期工具（如 `verify-mention-tiptap-attrs.cjs`），**禁止**长期堆积 `selftest-*`。

### 功能自测脚本约定（强制）

1. 交付时允许临时写 `scripts/selftest_*.sh` 或 `frontend/scripts/selftest-*.js` 做验证。  
2. **自测通过并写入交付报告后，必须立即删除这些临时脚本**，不要提交、不要留在仓库。  
3. 交付报告里写清：测了什么、命令/结果摘要即可；**不要**靠留文件当说明书。

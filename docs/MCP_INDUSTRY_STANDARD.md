# Model Context Protocol（MCP）行业标准与设计思路整理

> **文档性质**：调研笔记，不涉及本仓库实现，不提出项目改造方案。  
> **整理日期**：2026-07-28  
> **信息来源政策**：仅收录可追溯的官方文档 / 官方公告 / 官方规范；文中每条关键结论均标注来源 URL。未标注来源的内容不进入本文。  
> **非目标**：不评价本仓库现状；不写实现代码；不把第三方解读博客当作事实来源（第三方文仅作“有无此说法”的交叉提示时，不进入正文结论）。

---

## 0. 版本与事实边界（先读）

| 项目 | 官方现状 | 来源 |
|------|----------|------|
| **当前协议版本（Current）** | `2025-11-25` | [Versioning](https://modelcontextprotocol.io/docs/learn/versioning) |
| **规范入口（latest）** | 指向当前规范；正文仍描述 *Stateful connections* + `initialize` 协商 | [Specification / latest](https://modelcontextprotocol.io/specification/latest) |
| **`2026-07-28` 规范页** | 本文抓取时 `https://modelcontextprotocol.io/specification/2026-07-28` 返回 **404** | 抓取结果（2026-07-28） |
| **`2026-07-28` Release Candidate** | 官方博客声明：RC 已锁定（2026-05-21），最终规范计划于 **2026-07-28** 发布；含破坏性变更（无状态核心等） | [MCP Blog: 2026-07-28 RC](https://blog.modelcontextprotocol.io/posts/2026-07-28-release-candidate/) |

**阅读建议**：

1. 以 **`2025-11-25` 规范** 作为当前可落地的权威基线。  
2. 以 **`2026-07-28` RC 博客 + 对应 SEP** 作为“即将落地的方向”，在正式规范页可访问前，不把它当作已发布 Current。  
3. 下文凡写「当前规范」均指 `2025-11-25`；凡写「RC / 下一版方向」均指 `2026-07-28` 相关官方材料。

---

## 1. MCP 是什么（官方定义）

**一句话（官方类比）**：MCP 是连接 AI 应用与外部系统的开放标准，官方比喻为「AI 应用的 USB-C」。  
来源：[What is MCP?](https://modelcontextprotocol.io/docs/getting-started/intro) / [modelcontextprotocol.io](https://modelcontextprotocol.io/)

**解决问题（Anthropic 发布语）**：模型能力在提升，但与数据/系统隔离；每个数据源各自定制集成，难以规模化。MCP 用统一开放协议替代碎片化集成。  
来源：[Introducing the Model Context Protocol（2024-11-25）](https://www.anthropic.com/news/model-context-protocol)

**官方明确范围边界**：

> MCP focuses solely on the protocol for context exchange—it does not dictate how AI applications use LLMs or manage the provided context.

来源：[Architecture overview](https://modelcontextprotocol.io/docs/learn/architecture)

**灵感来源（规范原文）**：部分灵感来自 Language Server Protocol（LSP）——LSP 标准化“语言能力如何挂到编辑器”；MCP 标准化“上下文与工具如何挂到 AI 应用”。  
来源：[Specification 2025-11-25](https://modelcontextprotocol.io/specification/2025-11-25)

---

## 2. 行业地位与治理（谁在管、为何算“行业标准”）

### 2.1 起源与捐赠

| 事件 | 时间 | 来源 |
|------|------|------|
| Anthropic 开源发布 MCP | 2024-11-25 | [Anthropic 公告](https://www.anthropic.com/news/model-context-protocol) |
| Anthropic 将 MCP 捐赠给 Linux Foundation 下的 Agentic AI Foundation（AAIF） | 2025-12-09 | [Anthropic: Donating MCP…](https://www.anthropic.com/news/donating-the-model-context-protocol-and-establishing-of-the-agentic-ai-foundation) |
| Linux Foundation 正式宣布 AAIF；MCP、goose、AGENTS.md 为创始项目 | 2025-12-09 | [LF 新闻稿](https://www.linuxfoundation.org/press/linux-foundation-announces-the-formation-of-the-agentic-ai-foundation) |

AAIF Platinum 成员（LF 新闻稿列出）：Amazon Web Services、Anthropic、Block、Bloomberg、Cloudflare、Google、Microsoft、OpenAI。  
来源：[LF 新闻稿](https://www.linuxfoundation.org/press/linux-foundation-announces-the-formation-of-the-agentic-ai-foundation)

OpenAI 官方：联合创立 AAIF；称自身早期采用并贡献 MCP，并用于 ChatGPT connectors / apps 等。  
来源：[OpenAI: Agentic AI Foundation](https://openai.com/index/agentic-ai-foundation/)

LF 新闻稿对 MCP 的表述：连接 AI 模型到 tools、data、applications 的通用标准协议；并列举已被 Claude、Cursor、Microsoft Copilot、Gemini、VS Code、ChatGPT 等平台采用（此为 LF / Anthropic 在新闻稿中的表述）。  
来源：[LF 新闻稿](https://www.linuxfoundation.org/press/linux-foundation-announces-the-formation-of-the-agentic-ai-foundation)

### 2.2 项目法律与技术治理（官方）

- 法律实体：**Model Context Protocol a Series of LF Projects, LLC**；政策见 lfprojects.org。  
- 代码与规范贡献默认 **Apache License 2.0**；文档（规范除外）默认 **CC BY 4.0**。  
- 技术治理层级：Lead Maintainers（BDFL）→ Core Maintainers → Maintainers → Contributors；变更通过 **SEP（Specification Enhancement Proposal）**。  
来源：[Governance and Stewardship](https://modelcontextprotocol.io/community/governance)

当前 Lead Maintainers（官方页列出）：David Soria Parra、Den Delimarsky。  
来源：同上。

### 2.3 官方设计原则（评估 SEP / Extension 的准则）

来源：[Design Principles](https://modelcontextprotocol.io/community/design-principles)

| 原则 | 官方要点（摘要） |
|------|------------------|
| Convergence over choice | 一个问题尽量一种解法，避免生态碎片化 |
| Composability over specificity | 只提供基础原语；能用 tools/resources/prompts/tasks 组合出来的，不进核心 |
| Interoperability over optimization | 能力协商，优雅降级，不为“全员同等能力”优化 |
| Stability over velocity | 增加容易、删除几乎不可能；为几十年而不是季度优化 |
| Capability over compensation | 不为“当前模型不够强”永久加结构 |
| Demonstration over deliberation | 优先真实实现证据，而非纯理论争论 |
| Pragmatism over purity | 为采用与可用性做务实折中 |
| Standardization over innovation | 标准化已验证模式；创新先走 Extensions |

---

## 3. 架构思路（Host / Client / Server）

来源：[Architecture overview](https://modelcontextprotocol.io/docs/learn/architecture)

### 3.1 参与者

```
MCP Host（AI 应用，如 Claude Desktop / VS Code）
  ├── MCP Client 1  ──dedicated──► MCP Server A（本地，如 filesystem）
  ├── MCP Client 2  ──dedicated──► MCP Server B（本地，如 database）
  └── MCP Client 3  ──dedicated──► MCP Server C（远程，如 Sentry）
```

- **Host**：协调并管理一个或多个 MCP Client 的 AI 应用。  
- **Client**：Host 内对某个 Server 的连接器；每个 Server 对应一个 Client。  
- **Server**：向 Client 提供上下文与能力的程序（本地或远程均可）。

官方例子：VS Code 作为 Host；连 Sentry remote server、本地 filesystem server 时，分别实例化不同 Client。

### 3.2 两层结构

| 层 | 职责 |
|----|------|
| **Data layer** | JSON-RPC 2.0；生命周期；tools / resources / prompts；notifications；client 侧 sampling / elicitation 等 |
| **Transport layer** | 连接建立、消息分帧、鉴权；官方两种：stdio、Streamable HTTP |

同一 JSON-RPC 语义可跑在不同传输之上。

### 3.3 当前规范的生命周期（`2025-11-25`）

协议被描述为 **stateful**，需要生命周期管理：

1. Client 发 `initialize`（`protocolVersion`、`capabilities`、`clientInfo`）  
2. Server 回 `InitializeResult`（协商后的版本、`capabilities`、`serverInfo`）  
3. Client 发 `notifications/initialized`  
4. 随后进行 `*/list`、`tools/call` 等  

来源：[Architecture overview](https://modelcontextprotocol.io/docs/learn/architecture)、[Specification](https://modelcontextprotocol.io/specification/2025-11-25)

版本协商：双方可支持多版本，但**会话内必须约定单一版本**；失败则优雅断开。  
来源：[Versioning](https://modelcontextprotocol.io/docs/learn/versioning)

---

## 4. 核心原语（行业通用能力模型）

来源：规范总览 [Specification](https://modelcontextprotocol.io/specification/2025-11-25)、[Architecture](https://modelcontextprotocol.io/docs/learn/architecture)

### 4.1 Server → Client（Server 暴露）

| 原语 | 控制方（官方交互模型） | 作用 | 关键方法 |
|------|------------------------|------|----------|
| **Tools** | **Model-controlled**（模型可自动发现并调用） | 可执行函数：查库、调 API、计算等 | `tools/list`、`tools/call`；可选 `notifications/tools/list_changed` |
| **Resources** | **Application-driven**（Host 决定如何纳入上下文） | 按 URI 暴露的数据/上下文 | `resources/list`、`resources/read`、`resources/templates/list`；可选 subscribe / list_changed |
| **Prompts** | **User-controlled**（意图是用户显式选用，如 slash command） | 可参数化的提示词/工作流模板 | `prompts/list`、`prompts/get` |

#### Tools（要点）

来源：[Tools](https://modelcontextprotocol.io/specification/2025-11-25/server/tools)

- 定义含：`name`、`description`、`inputSchema`（JSON Schema，默认 2020-12）、可选 `outputSchema`、`annotations`、`execution.taskSupport` 等。  
- 结果：`content[]`（text / image / audio / resource_link / embedded resource）+ 可选 `structuredContent`；业务失败用 `isError: true`（仍是 result，不是 JSON-RPC error）。  
- **安全**：SHOULD 始终有人在环、可拒绝调用；annotations **MUST** 视为不可信（除非信任该 server）；server MUST 校验输入、访问控制、限流、净化输出。  
- **错误分层**：协议错误（未知工具等）vs 工具执行错误（供模型自纠正）。

#### Resources（要点）

来源：[Resources](https://modelcontextprotocol.io/specification/2025-11-25/server/resources)

- 每个资源有 URI（RFC3986）；可读 text 或 binary（blob base64）。  
- 支持 URI Template（RFC6570）参数化资源。  
- 可选 annotations：`audience`、`priority`、`lastModified`。  
- 常见 scheme：`https://`、`file://`、`git://`（列表非穷尽）。  
- `2025-11-25` 中资源不存在错误码示例为 `-32002`（RC 方向中有 SEP-2164 拟改为标准 `-32602`，见第 8 节）。

#### Prompts（要点）

来源：[Prompts](https://modelcontextprotocol.io/specification/2025-11-25/server/prompts)

- 返回 `messages[]`（role + content），可含 text / image / audio / embedded resource。  
- MUST 校验输入输出以防注入与未授权资源访问。

### 4.2 Client → Server（Client 暴露，供 Server 反向请求）

来源：[Specification](https://modelcontextprotocol.io/specification/2025-11-25)、[Architecture](https://modelcontextprotocol.io/docs/learn/architecture)

| 原语 | 作用 |
|------|------|
| **Sampling** | Server 请求 Host 侧 LLM 完成（保持 server 模型无关） |
| **Roots** | Server 询问可操作的 URI/文件系统边界 |
| **Elicitation** | Server 向用户请求额外信息或确认 |

另有工具型能力：Progress、Cancellation、Error reporting、Logging、Pagination、Completion 等。

**注意（RC 方向）**：Roots / Sampling / Logging 在 `2026-07-28` RC 中被标注为 **Deprecated**（仍可用一段时间，见第 8 节）。  
来源：[RC 博客](https://blog.modelcontextprotocol.io/posts/2026-07-28-release-candidate/)

### 4.3 Tasks

- 在 `2025-11-25` 中作为 **Experimental** 工具型能力出现（durable / deferred 执行）。  
- RC 方向：Tasks **毕业为 Extension**（非核心），生命周期按无状态模型重塑。  
来源：[Architecture](https://modelcontextprotocol.io/docs/learn/architecture)、[RC 博客](https://blog.modelcontextprotocol.io/posts/2026-07-28-release-candidate/)

---

## 5. 传输层（Transports）

来源：[Transports 2025-11-25](https://modelcontextprotocol.io/specification/2025-11-25/basic/transports)

### 5.1 stdio（本地进程）

- Client 拉起 Server 子进程；stdin/stdout 交换 JSON-RPC；消息按换行分隔且不得含嵌入换行。  
- stderr 可用于日志；Client SHOULD NOT 假定 stderr 即错误。  
- Clients **SHOULD** 尽可能支持 stdio。  
- 鉴权：规范说 STDIO **SHOULD NOT** 走 HTTP OAuth 规范，而从环境取凭据。  
  来源：[Authorization](https://modelcontextprotocol.io/specification/2025-11-25/basic/authorization)

### 5.2 Streamable HTTP（远程 / 多客户端）

- 替代旧版（2024-11-05）的 HTTP+SSE。  
- Server 提供单一 MCP endpoint，支持 POST（及可选 GET 开 SSE）。  
- POST 可返回 `application/json` 或 `text/event-stream`；Client MUST 两者都支持。  
- 可选 Session：`InitializeResult` 响应可带 `MCP-Session-Id`；若返回，后续请求 MUST 携带。  
- HTTP 后续请求 MUST 带 `MCP-Protocol-Version` 头。  
- 安全要求（MUST/SHOULD）：校验 `Origin` 防 DNS rebinding；本地绑定 localhost；实现认证。

### 5.3 Custom transports

允许自定义，但 MUST 保持 JSON-RPC 消息格式与生命周期要求。

---

## 6. 授权（HTTP 传输，官方基线）

来源：[Authorization 2025-11-25](https://modelcontextprotocol.io/specification/2025-11-25/basic/authorization)

**原则**：

- Authorization **OPTIONAL**。  
- 使用 HTTP 传输时 SHOULD 遵循本规范；STDIO 不走本规范。  
- 基于 **OAuth 2.1**（草案）及相关 RFC 子集。

**角色映射**：

- MCP Server ≈ OAuth 2.1 Resource Server  
- MCP Client ≈ OAuth 2.1 Client  
- Authorization Server 独立或与 RS 同部署

**硬性要求摘要**：

| 要求 | 内容 |
|------|------|
| Protected Resource Metadata | MCP servers **MUST** 实现 RFC9728；clients **MUST** 用其做 AS 发现 |
| AS 发现 | AS MUST 提供 RFC8414 与/或 OIDC Discovery；clients MUST 两者都支持 |
| Resource Indicators | Clients **MUST** 实现 RFC8707，在授权与 token 请求中带 `resource`，绑定到 MCP server 规范 URI |
| Token 使用 | 典型以 `Authorization: Bearer` 访问受保护资源（教程与安全文档亦按此路径描述） |

另有 Dynamic Client Registration（MAY）、Client ID Metadata Documents（SHOULD）等。

**企业向扩展**（官方 Extensions 目录存在）：Enterprise-Managed Authorization、OAuth Client Credentials 等。  
索引：[llms.txt Extensions](https://modelcontextprotocol.io/llms.txt)

---

## 7. 安全与信任模型（规范强制原则）

来源：[Specification — Security and Trust & Safety](https://modelcontextprotocol.io/specification/2025-11-25)

四条关键原则：

1. **User Consent and Control**：用户明确同意并理解数据访问与操作；保留控制权；清晰 UI。  
2. **Data Privacy**：暴露用户数据前 Host 必须获得同意；未经同意不得把 resource 数据传到别处；适当访问控制。  
3. **Tool Safety**：工具 ≈ 任意代码执行；annotations 默认不可信；调用前明确同意；用户应理解工具行为。  
4. **LLM Sampling Controls**：采样需用户批准；用户控制是否采样、实际 prompt、server 可见结果；协议故意限制 server 对 prompt 的可见性。

协议层无法强制上述原则；实现者 **SHOULD** 做同意流、文档、访问控制、安全最佳实践与隐私设计。

补充攻击面文档：[Security Best Practices](https://modelcontextprotocol.io/docs/tutorials/security/security_best_practices)  
（含 Confused Deputy、Token Passthrough、Session Hijacking 等官方讨论；实施前应通读原文。）

---

## 8. Host / Client 侧官方最佳实践（规模化）

来源：[Client Best Practices](https://modelcontextprotocol.io/docs/develop/clients/client-best-practices)

当 Host 连接大量 Server、工具成百上千时，官方指出两类模式：

### 8.1 Progressive Tool Discovery（渐进发现）

- 问题：把全部 `tools/list` 定义塞进模型上下文会浪费 token、增加延迟、损害表现。  
- 做法：Host 仍可拉取定义，但延迟注入模型；向模型提供轻量 `search_tools` 元工具；按需加载完整 schema。  
- 建议阈值阈值：工具定义占用上下文约 **1%–5%** 时切换到渐进发现。  
- 检索策略：关键词 / Embedding / 子 Agent / Hybrid；也可优先使用模型厂商内置 tool search。  
- 三层：Catalog → Inspect → Execute。  
- 可扩展到按需连接/断开整个 Server。  
- 注意与 **Prompt Caching** 的交互：中途增删 tools 数组可能破坏缓存。

### 8.2 Programmatic Tool Calling / Code Mode

- 问题：链式工具时中间结果反复过模型，费 token、增延迟。  
- 做法：模型写代码；在沙箱中调 MCP 工具；只把最终结果/日志回模型。  
- Host 作 broker：持有凭据，拦截沙箱函数调用并转发 `tools/call`。  
- 安全：网络隔离、按次授权、跨 server 数据仍按不可信输入处理、资源限制等。

这两条是**官方 Host 工程实践**，不是协议强制 MUST；但对“企业级多 Server Agent”是规范站点明确推荐的方向。

---

## 9. 路线图与 `2026-07-28` 方向（官方）

### 9.1 官方 Roadmap（2026-03-05 更新）

来源：[Roadmap](https://modelcontextprotocol.io/development/roadmap)

优先级领域：

1. **Transport Evolution and Scalability**（无状态、水平扩展、Server Cards）  
2. **Agent Communication**（Tasks 生命周期补齐）  
3. **Governance Maturation**  
4. **Enterprise Readiness**（审计可观测、企业托管鉴权、网关/代理、配置可移植）

Horizon：Triggers/Events、结果流式与引用、更细安全与授权、Extensions 生态等。

### 9.2 `2026-07-28` RC 关键变化（博客摘要）

来源：[The 2026-07-28 MCP Specification Release Candidate](https://blog.modelcontextprotocol.io/posts/2026-07-28-release-candidate/)

| 主题 | 变化要点 |
|------|----------|
| Stateless core | 去掉 `initialize`/`initialized` 握手与协议级 `Mcp-Session-Id`；每请求自包含；新增 `server/discover` |
| 应用状态 | 协议不管会话；需要状态时用显式 handle（如 `basket_id`）由模型在参数中传递 |
| MRTR | Server 用 `InputRequiredResult` + `requestState` 代替长时间挂起 SSE；Client 补齐输入后重放请求 |
| 可运维性 | 强制 `Mcp-Method` / `Mcp-Name` 头；list/read 结果带 `ttlMs`/`cacheScope`；`_meta` 中固化 W3C Trace Context 键名 |
| Extensions 一等公民 | reverse-DNS ID、独立版本；官方扩展：MCP Apps、Tasks（从实验核心迁出） |
| Auth 加固 | 更贴近 OAuth/OIDC 实操（如 RFC9207 `iss`、OIDC `application_type`、refresh token 指引等） |
| 弃用 | Roots / Sampling / Logging → Deprecated（生命周期至少 12 个月窗口） |
| Schema | Tools schema 提升到完整 JSON Schema 2020-12 能力（SEP-2106） |

**再次强调**：截至本文整理时，正式规范页 `…/specification/2026-07-28` 仍不可访问；落地实现前请以规范站 Current + 发布后 changelog 为准。

---

## 10. 能力与职责边界（从官方材料抽出的“思路骨架”）

以下是对官方定义的结构性归纳（每条均可回溯上文来源），**不是**本仓库建议：

1. **协议只管连接与交换**：不规定 LLM 如何用、Agent 如何编排（Architecture）。  
2. **三类 Server 原语分工清晰**：Tools（模型控）、Resources（应用控）、Prompts（用户控）。  
3. **双向**：不仅 Client 调 Server，Server 也可在能力协商后 elicitation / sampling（当前规范）；RC 将部分能力弃用或外置。  
4. **传输与鉴权分层**：本地 stdio vs 远程 Streamable HTTP；HTTP 走 OAuth 2.1 系标准。  
5. **安全默认假设最坏**：工具=任意执行；描述/注解默认不可信；人在环。  
6. **演进机制企业化**：LF/AAIF 中立托管 + SEP + Extensions + Feature Lifecycle（Active → Deprecated ≥12 个月 → Removed）。  
7. **Host 规模化要另做功课**：渐进发现与 Code Mode 是官方 Host 实践，不属于“写一个 Server 就完事”。

---

## 11. 官方项目清单（便于继续深挖）

来源：[Architecture — Scope](https://modelcontextprotocol.io/docs/learn/architecture)、[llms.txt](https://modelcontextprotocol.io/llms.txt)

| 组件 | 链接 |
|------|------|
| 官网 / 概念 | https://modelcontextprotocol.io/ |
| 当前规范 | https://modelcontextprotocol.io/specification/2025-11-25 |
| Schema（权威） | https://github.com/modelcontextprotocol/specification （schema.ts） |
| SDKs | https://modelcontextprotocol.io/docs/sdk |
| Inspector | https://github.com/modelcontextprotocol/inspector |
| Reference servers | https://github.com/modelcontextprotocol/servers |
| Registry | https://modelcontextprotocol.io/registry/about |
| SEPs 索引 | https://modelcontextprotocol.io/seps/ |
| 设计原则 | https://modelcontextprotocol.io/community/design-principles |
| 治理 | https://modelcontextprotocol.io/community/governance |
| Roadmap | https://modelcontextprotocol.io/development/roadmap |
| RC 博客 | https://blog.modelcontextprotocol.io/posts/2026-07-28-release-candidate/ |
| Anthropic 发布 | https://www.anthropic.com/news/model-context-protocol |
| Anthropic 捐赠 | https://www.anthropic.com/news/donating-the-model-context-protocol-and-establishing-of-the-agentic-ai-foundation |
| LF AAIF 新闻稿 | https://www.linuxfoundation.org/press/linux-foundation-announces-the-formation-of-the-agentic-ai-foundation |
| OpenAI AAIF | https://openai.com/index/agentic-ai-foundation/ |
| 文档总索引 | https://modelcontextprotocol.io/llms.txt |

---

## 12. 本文未覆盖 / 需你确认是否继续整理

下列主题官方有专页，但本文为控制篇幅只列入口，**未全文展开**：

- Elicitation / Sampling / Roots 详细消息格式  
- Tasks（core experimental → extension）完整状态机  
- MCP Apps（SEP-1865）UI 沙箱与 iframe 模型  
- Registry 发布与审核政策  
- Enterprise-Managed Authorization 扩展细节  
- 各语言 SDK Tier 体系（SEP-1730）  

若你下一步需要，建议按优先级指定一块做「精读笔记 + 决策相关摘录」（仍不碰本仓库代码）。

---

## 附录 A：抓取时的可验证事实

| 检查项 | 结果 |
|--------|------|
| `modelcontextprotocol.io` 可访问 | 是 |
| Current version 声明为 `2025-11-25` | 是（Versioning 页） |
| `specification/2026-07-28` | **404**（2026-07-28 抓取） |
| RC 博客声明最终规范 2026-07-28 发布 | 是 |
| 本文未阅读本仓库业务代码 | 是（按你的要求） |

---

*完。请审阅；若某条结论你认为“不够官方”或需要补某一 SEP 原文，指出章节号即可继续补齐。*

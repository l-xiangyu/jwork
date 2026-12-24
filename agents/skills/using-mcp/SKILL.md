---
name: using-mcp
name-cn: MCP 使用说明
description: 说明本轮已挂载的 MCP 远端工具如何使用。MCP 能否出现由员工 mcp_enabled 与 Host 决定，本 Skill 不是开关。当用户消息含 [@mcp:...] 或需要调用 MCP 工具时加载。
---

# Using MCP

## What this skill is (and is not)

- **Not a switch.** Whether MCP tools appear in this turn is decided by: employee `mcp_enabled` → enabled servers → optional `@mcp` / employee allowlist narrowing → Host mount.
- **This skill** only explains how to use tools that are already in the current tools list.

## How tools appear

When MCP is allowed for the employee, Host mounts remote tools into this turn.

### Direct mount (few tools)

Tools appear as:

```text
mcp__{server_name}__{tool_name}
```

- Wire name on the MCP server stays the original tool name; you call the `mcp__…` name from the tools list.
- Description usually starts with `[MCP:server_name]`.
- Read each tool's JSON Schema from the tools list before calling. Do **not** invent parameter names.

### Progressive discovery (many tools)

When the Host judges that full tool schemas would cost too much context, the tools list instead contains only three meta-tools:

1. `mcp_search_tools` — keyword search; returns names + short descriptions
2. `mcp_inspect_tool` — load full JSON Schema for one name
3. `mcp_call_tool` — execute `{ name, arguments }` (stable tools array; do not invent direct `mcp__…` calls in this mode)

Workflow: search → inspect → call. Do not assume every `mcp__…` name is already in the tools array.

## `@mcp:server_name` = narrow, not enable

- With MCP enabled and **no** `@mcp`: all visible enabled servers (minus employee allowlist if set) are mounted.
- With `@mcp:foo` (or selector): only those named servers are mounted this turn.
- If the employee has MCP **disabled** and the user `@mcp`s → the turn fails with a capability error. Do not invent workarounds.

## Resources / Prompts (UI, not tools)

- Resources and Prompts are **not** AgentTools. User adds them via **MCP 上下文** (or API); Host injects `<mcp_resource>` / `<mcp_prompt>` into this turn's model-visible user message.
- Elicitation (form / URL) may appear mid `tools/call` as a separate panel — answer it; do **not** confuse it with `ask_user`.
- Sampling: if a server asks the Host to run an LLM (`sampling/createMessage`), the UI will ask the user to approve the request and the draft response. Do not invent sampling tools.
- Roots: Host may expose the current project workspace as a `file://` root to servers that ask `roots/list` — stay within that boundary.

## Do not use

- Do **not** call `list_mcp_tools` / `call_mcp_tool` (removed from the agent tool registry).
- Do **not** use `run_sdk_snippet` / Code Mode / fictional `mcp_list_*` tools to talk to MCP.
- Do **not** put secrets (API keys, tokens) into arguments or user-visible text; Host injects auth at the transport layer.

## Workflow

1. Check the current tools list: either `mcp__…` (direct) or `mcp_search_tools` / `mcp_inspect_tool` / `mcp_call_tool` (progressive).
2. Pick the tool that matches the user intent; follow its schema (or inspect first in progressive mode).
3. Call it like any other function tool. On `isError` / error text, fix args or tell the user — do not silently retry forever.

## Env placeholders in reusable MCP configs (admin / skill templates)

Sensitive values in saved server configs may use `${VAR_NAME}` in `url` / `headers` / `token` / stdio `env` only. Ask the user to set env via env-manager before connect. Never paste personal keys into skill docs.

---
name: deal-expats
name-cn: 项目外派申请
description: 填写投管系统「项目外派申请」表单。用户 @本技能或要求填写外派时使用。
tags: [form-filling]
---

# 项目外派申请（deal-expats）

## 适用场景

在某个**项目（deal）**下填写**外派申请**主表。先确定项目主体，再从材料提取字段，**Markdown 预览**后等用户明确说「保存表单」再写库, 操作完成后通知用户[表单填写成功或失败原因](成功后只返回用户能看懂的信息不要展示json等非标准化文本, 如果失败说明详细原因)

## 连接信息
> token: {token}

| 项 | 值 |
|----|-----|
| 基址 | `https://jbs-backend.example.com` |
| Authorization | `docs/本地测试接口.txt` 第一行 `Authorization:` 后的整段 token（调用接口时放入请求头） |

调用外部接口时统一带头：

```text
Authorization: {token}
Content-Type: application/json
```

## 工具用法（通用，不写死在代码里）

本 Skill 通过**通用工具**调投管接口（工具名以系统已注册为准）：

| 操作 | 工具 | 说明 |
|------|------|------|
| 查项目、字典、保存表单 | `http_request` | `method` + `url` + 可选 `body`；请求头带 Authorization（见上表） |

> 若当前 Agent 尚未挂载 `http_request`，先完成字段提取与 Markdown 预览，并告知用户接口工具待接入后再保存。

## 工作流程

1. **读材料**：`read_files` / `inspect_document` 读取用户附件；结合用户正文综合理解（多附件默认全部读取）。
2. **定项目**：用户未指明项目时，`ask_user` 问「填到哪个项目下？」。
3. **查项目**：见下文「查项目接口」；按返回条数处理（0 / 1 / 多）。
4. **提取字段**：从材料提取保存 JSON 各字段；必填无依据则追问。
5. **字典转码**：展示文案 → 投管字典 HTTP（见下文；如 `isSeal` 用 `sys_yes_no`）。
6. **Markdown 预览**：表格列出拟填字段与取值，请用户核对。
7. **保存**：仅当用户明确说 **「保存表单」** 后，调用保存接口。
8. **读返回**：根据响应 `code` / `msg` 判断成败，原样反馈用户。

## 查项目接口

```http
GET https://jbs-backend.example.com/deal/dealBase/listDealBaseByDealName?dealName={关键字}
Authorization: {token}
```

**结果处理：**

| 情况 | 处理 |
|------|------|
| `data` 为空或 0 条 | 告知「没有发现相关项目」，**停止**，不猜测 |
| `data` 多条 | 列出 `dealName`（可加 `id` 缩写），`ask_user` 让用户选一条 |
| `data` 1 条 | 可用该条继续；若与用户描述明显不符仍须确认 |

**选中项目后记下（供保存用）：**

| 字段 | 取自查询结果 |
|------|----------------|
| `dealId` | 选中项顶层 **`id`** |
| `companyId` | 选中项顶层 **`companyId`**（**禁止**用 `updateBy.companyId` 或其他嵌套路径） |

## 字典转码

用 `http_request` 调投管字典（与本库 Agent 工具无关）：

```http
GET https://jbs-backend.example.com/system/dict/data/dictType/{dictType}/{dictLabel}
Authorization: {token}
```

成功时取根级 `data` 为系统 Value。

| 表单字段 | 调用方式 |
|----------|----------|
| `isSeal`（是否用印） | `dictType=sys_yes_no`，`dictLabel`=材料中的「是/否」 → 填入返回的 `data`（如 `Y` / `N`） |

## 保存接口

```http
POST https://jbs-backend.example.com/expats/dealExpats/save
Authorization: {token}
Content-Type: application/json
```

**Body 样例**（值按实际材料替换）：

```json
{
  "user": { "userId": "1" },
  "dealId": "<选中项 id>",
  "companyId": "<选中项顶层 companyId>",
  "level": "GJGLRY",
  "expatsTime": "2026-07-05",
  "expatsAddress": "外派地点",
  "isSeal": "Y",
  "fileList": [],
  "finish": "N",
  "actTitle": "申请标题",
  "oaSealDetailList": [
    {
      "investMainType": "manager",
      "investMain": "a1ae8c3b32934615aac48190f2f13fb9",
      "sealType": ["G", "F"],
      "remark": "备注",
      "investMainName": "航投私募"
    }
  ]
}
```

## 本表特殊说明

- `user.userId` 测试环境可用 `"1"`。
- `fileList` 首期传空数组 `[]`（附件上传待定）。
- `oaSealDetailList` 为子表数组；`sealType` 为字符串数组。
- **启动流程**：接口待补充；用户说「启动流程」时先完成保存，并说明流程接口尚未接入。
- 保存失败：原样说明 `msg`，建议用户联系开发人员。

## 暂缓

- 上传附件绑表单
- 启动审批流程接口
- 动态 Token 获取

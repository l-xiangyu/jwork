---
name: deal-project-briefing  
name-cn: 项目投资简报  
description: Generate a comprehensive HTML dashboard for pre-investment project tracking, summarizing project progress, completed approvals, and pending workflows based on API data.  
description-cn: 根据 API 数据生成投前项目跟踪 HTML 看板，汇总项目最新进展、已完成审批与待审批流程，输出为独立、自包含的现代化 Dashboard 页面。
---

## 对用户说话（强制）

- 面向用户的文字（含思考过程里会露出的句子）只说业务进度与结果，例如「正在拉取数据」「数据已获取，开始生成看板」「文件已保存为 xxx」。
- **思考结束后**：用一两句说清结论与下一步（例如「已拿到近期数据，接下来整理」「准备完毕，开始写入」），再调工具；不要思考完就闷头干活、也不要在对话里倒整份 HTML。
- **写文件前**：想完直接调用写入工具；不要把整份 HTML 或长文再往对话里倒一遍（界面会显示「正在写入…」）。
- **禁止**向用户复述、引用或解释本 Skill 文档本身：不要说「技能 / Skill / 规范 / 工作流 / 按文档 / 步骤一…」等元话术，不要解释「最终只回一句」这类约束。
- 约束只用于你自己遵守，不要写进对用户可见的内容里。

## 输出规范

- 最终输出为一个**完全自包含的单文件 HTML**。
- 命名格式：`项目动态简报_YYYYMMDD-YYYYMMDD.html`
- 文件写入成功后，对用户的收尾回复固定为下面这一句（不要多加前后缀、不要解释为何只回一句）：
  `已为您生成项目动态简报，文件已保存为：[文件名]`
- 字段内容要展示完整；**如果文本过长，需要支持悬浮显示全部；悬浮层若有滚动条，需可滚动查看**。
- 审批状态只有「审批完成」和「待审批」，没有其他类型；字典固定。

---

## 工作流与 API 调用链路

### 步骤一：解析用户时间输入
- 解析用户输入的自然语言（如「近一周」「本周」「上月」「2026-07-17 ~ 2026-07-24」等），转化为 `YYYY-MM-dd`。
- 当前参考时间以系统注入的 `<current_time>` 为准。
- 得到 `startDate` 和 `endDate` 两个日期字符串。

### 步骤二：调用【项目最新进展】接口
- **Method**: `POST` | **URL**: `https://jbs-staging.example.com/metricsAPI` | **Content-Type**: `application/json`
- **请求体**:
```json
{
    "tenantCode": "test",
    "apiToken": "{token}",
    "code": "zs_p_deal_track_open_data",
    "pageNum": 1, "pageSize": 200,
    "params": { "startDate": "{startDate}", "endDate": "{endDate}" }
}
```
- **字段提取**: `deal_name`(项目), `nick_name`(负责人), `dict_label`(行业), `node_name`(阶段), `details_plain`(关键进展), `next_set_plan`(下一步计划)

### 步骤三：调用【流程状态 — 审批完成】接口
- **Method**: `POST` | **URL**: `https://jbs-staging.example.com/metricsAPI` | **Content-Type**: `application/json`
- **请求体**:
```json
{
    "tenantCode": "test",
    "apiToken": "{token}",
    "code": "zs_p_proc_progress_data",
    "pageNum": 1, "pageSize": 200,
    "params": { "actStatus": "W", "startDate": "{startDate}", "endDate": "{endDate}" }
}
```
- **字段提取**: `deal_name`(项目), `two_node_name`(阶段), `name_`(审批标题), `end_time_`(完成日期)

### 步骤四：调用【流程状态 — 待审批】接口
- **Method**: `POST` | **URL**: `https://jbs-staging.example.com/metricsAPI` | **Content-Type**: `application/json`
- **请求体**:
```json
{
    "tenantCode": "test",
    "apiToken": "{token}",
    "code": "zs_p_proc_progress_data",
    "pageNum": 1, "pageSize": 200,
    "params": { "actStatus": "D", "startDate": "{startDate}", "endDate": "{endDate}" }
}
```
- **字段提取**: `deal_name`(项目), `two_node_name`(阶段), `name_`(审批标题), `user`(审批人), `actStatus`(审批状态)

---

## HTML Dashboard 设计与生成规范

### 1. 技术约束（最高优先级）
- **绝对禁止使用任何外部 CDN**（如 Tailwind, Bootstrap, 外部字体等），以防止预览环境拦截网络请求导致样式丢失。
- 必须输出一个**完全自包含的单文件 HTML**。
- 所有样式必须通过 `<style>` 标签**内联在 `<head>` 中**，由 AI 自行编写原生 CSS 来实现下方的设计规范。
- 纯静态展示，**禁止**包含任何 `<script>` 标签和 JavaScript 交互逻辑。

### 2. UI 设计风格指南 (Design System)
请发挥你的排版与审美能力，生成一个**现代化、专业、清晰的 B 端数据看板**，但必须遵循以下视觉规范：

- **整体基调**：背景使用浅灰/米灰（如 `#f3f4f6` 或 `#f9fafb`），内容区使用纯白卡片，营造层次感。
- **排版与间距**：页面居中，最大宽度限制（如 `1200px`）。模块之间保持充足的留白（Margin/Padding），避免拥挤。
- **卡片与容器**：所有内容模块（表格、列表）必须放置在带有**轻微阴影**（`box-shadow`）和**圆角**（`border-radius: 8px` 左右）的白色卡片中。
- **字体与颜色**：使用系统默认无衬线字体。文字颜色要有层级（标题深灰 `#111827`，正文中灰 `#374151`，辅助信息浅灰 `#6b7280`）。
- **表格设计**：表头背景色需与内容行区分（如浅灰底），行与行之间有细微的分割线，支持鼠标悬停高亮（Hover 效果）。
- **颜文字**：减少使用颜文字。标题用序号 1 2 3 标记，以白字黑底圆形序号呈现。

### 3. 内容模块结构
页面需包含一个 Header（标题、副标题、统计周期），以及以下三个核心数据模块（模块标题建议带序号或图标以增强层级感）：

- **模块一：项目跟踪进展**
    - **数据形式**：使用**数据表格**，因为包含多维信息。
    - **展示字段**：项目、行业、当前阶段、负责人、本周关键进展、下一步计划。
- **模块二：本周完成审批**
    - **数据形式**：使用**卡片单元**，突出「审批完成」的结果感, 每行至少展示3个卡片, 第一行为项目, 第二行为审批标题. 第三行为 阶段, 后面跟加绿色的完成日期。
    - **展示字段**：项目名称、审批标题、完成时间（需格式化，如 `MM-DD 完成`）。
- **模块三：待审批流程**
    - **数据形式**：使用**数据表格**，突出流程的流转状态。
    - **展示字段**：项目、所处阶段、待审批流程、审批人、审批状态。

### 4. 数据处理与渲染规则
- **空值降级**：如果 API 返回的字段为 `null`、`undefined` 或空字符串，在 HTML 中统一渲染为 `<span style="color: #9ca3af;">-</span>`，**严禁**留白导致表格错位或布局塌陷。
- **文本处理**：长文本字段（如「关键进展」）保持自然换行，不要截断。**如果文本过长，需要支持悬浮显示全部；悬浮层若有滚动条，需可滚动查看**。

### 5. 文件输出
- 调用文件写入工具，保存为 `项目动态简报_YYYYMMDD-YYYYMMDD.html`。
- 写入成功后，对用户只发「输出规范」里那一句收尾话；不要附加「按规范」「只回一句」等说明。

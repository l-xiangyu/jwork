---
name: deal-track
name-cn: 项目跟踪
description: 填写投管系统「项目跟踪」表单，支持单条或会话内多条连续创建、修改、查询、删除；有附件时须先按 upload-file 上传再填表。用户 @本技能 或要求处理项目跟踪时使用。
---

# 项目跟踪（deal-track）

## 连接信息
Authorization: {token}

## 注意事项
1. 文本预览: markdown展示时: 短文本字段：采用双字段同行的 Markdown 表格布局；
   长文本字段：采用单字段独占一行表格布局，确保完整展示和可读性,不要截断长文本内容。
2. Markdown 预览面向最终用户，不展示技术字段或内部标识，只展示用户可理解的信息。
3. 金额需要千分位, 并且带上单位 
4. 日期格式：YYYY-MM-DD HH:mm:ss（根据实际日期/时间展示需求，可调整为 YYYY-MM-DD 或 YYYY-MM-DD HH:mm:ss） 
5. 表格中需要显示绑定到表单的附件名称, 如果没有则显示无
6. 字段中如果有默认值, 必须使用默认值.不要再对用户进行提问

## 核心工作流程
1. 获取并缓存当前用户：调用 /system/user/getLoginUserIdName 获取 userId 和 nickName，缓存在当前会话上下文中。
2. 意图识别与拆分：若用户要求处理多条跟踪，需将任务拆分为 N 个独立的跟踪记录对象。
3. 前置校验（针对修改/删除）：若用户未提供目标记录的 id，必须 ask_user 要求提供。
4. 查项目（仅新增时）：
   - 关键字来自用户/材料；过宽且多结果时先收窄关键字。
   - 调用查项目接口。0 条则停止；1 条则锁定该条 `dealId`+`companyId`+`dealName`；多条则用带 id 的 options 让用户选一条后锁定三元组。
5. **处理附件（有文件则必做，无文件跳过并令 fileList=`[]`）**：
   - 条件：出现 `<attached_files>`，或用户要求把工作区文件绑到表单。
   - 动作：`read_skills(skill_names=["upload-file"])`，按该技能完成上传（`dataType=deal_track`）。
   - 成功：得到 `fileList=[{"id":"<fileId>","name":"<fileName>"},…]`，再进入下一步。
   - 失败：原样反馈 msg，**停止**（不得继续追问字段或保存）。
6. 提取字段与默认值填充：从材料提取字段。对未提及的必填字段，严格按「字段映射与业务规则」应用默认值或追问。
7. 字典转码：遇到字典字段，调用字典接口将中文 Label 转为系统所需的 Value。
8. 文本预览： 使用 Markdown 表格展示
9. 执行保存/删除：仅当用户明确说「保存」或「确认删除」后调用对应接口；有附件未上传成功则不得保存。
10. 结果反馈：根据响应 code / msg 判断成败；成功时反馈的项目名必须与本次提交的 dealId 锁定名一致。


## 接口定义

### 1. 获取当前登录用户 (会话初始化)
- Method: GET Content-Type: application/json
- URL: https://jbs-backend.example.com/system/user/getLoginUserIdName
- 说明: 提取返回 JSON 中的 data.userId 和 data.nickName。

### 2. 查项目接口 (获取项目基础信息)
- Method: GET
- URL: https://jbs-backend.example.com/deal/dealBase/listDealBaseByDealName?dealName={关键字}
- 结果处理：
  - 0 条：告知「没有发现相关项目」，停止当前记录的处理。
  - 多条：`ask_user` 的 options 每项格式建议：`{dealName}（dealId={id}）`；选定后锁定顶层 `id`→dealId、顶层 `companyId`、`dealName`（禁止嵌套路径；禁止只凭名称事后回填 id）。
  - 1 条：直接锁定顶层 `id`→dealId、顶层 `companyId`、`dealName`。
  - 关键字过宽导致结果过多（难一屏选择）：先请用户提供更精确关键字再查。

### 3. 字典转码接口
- Method: GET Content-Type: application/json
- URL: https://jbs-backend.example.com/system/dict/data/multiDictConverter
- 说明: 将材料中的中文描述转换为系统值。可多个字典同时处理
    示例: [{"sys_yes_no":"是"}, {"sys_yes_no":"否"}]
- 解析规则: 成功时返回 [{"sys_yes_no": "Y"}, {"sys_yes_no": "N"}]

### 4. 查询跟踪详情 (用于修改前回显)
- Method: GET Content-Type: application/json
- URL: https://jbs-backend.example.com/track/dealTrack/{id}

### 5. 保存接口 (新增 / 修改)
- Method: POST Content-Type: application/json
- URL: https://jbs-backend.example.com/track/dealTrack/save
- Body 结构：见下文「字段映射与业务规则」。
- 响应逻辑: 
  - 新增时：isNewRecord 必须为 true，且不传 id（或传空）。
  - 修改时：isNewRecord 必须为 false，且必须传入待修改记录的 id。

### 6. 删除接口
- Method: DELETE Content-Type: application/json
- URL: https://jbs-backend.example.com/track/dealTrack/{id}
- 说明: 执行前必须向用户二次确认。

### 7. 附件上传
- 不在本 Skill 展开 multipart 细节。
- 统一：`read_skills(["upload-file"])` 后按该技能执行；业务类型 `dataType=deal_track`，结果写入本表 `fileList`。

---

## 字段映射与业务规则 (核心逻辑)

| 字段              | 中文说明    | 必填           | 默认值           | 规则                                                                                                                   |
|-----------------|---------|--------------|---------------|----------------------------------------------------------------------------------------------------------------------|
| user.userId     | 创建人ID   | 必填           |               | 从「获取当前登录用户」接口缓存的 userId 获取。                                                                                          |
| isNewRecord     | 是否新增    | 必填           |               | true: 新增, false: 修改。                                                                                                 |
| id              | 主键ID    | 修改/删除时必填     |               | 修改/删除时必填，新增时不传。                                                                                                      |
| dealId          | 项目ID    | 必填           |               | **仅**使用查项目后锁定的顶层 `id`；禁止用项目名称猜测其它记录的 id。                                                                 |
| companyId       | 公司ID    | 必填           |               | **仅**使用同一条锁定记录顶层的 `companyId`（禁止嵌套路径）。                                                                          |
| fileList        | 附件      | 非必填          | `[]`          | 有附件时必须来自 `upload-file` 成功结果 `[{"id":"<fileId>","name":"<fileName>"}]`；无附件传 `[]`。禁止手写假 id。 |
| happenTime      | 发生时间    | 必填           | 当前时间          | 格式严格为 ISO 8601 (yyyy-MM-dd'T'HH:mm:ss.SSSXXX，例如 2026-07-14T21:50:00.000+08:00)。                                      |
| itemType        | 事项类型    | 必填           |               | 默认硬编码传 "XMGZJZ" (对应 Label: 项目跟踪进展)。                                                                                  |
| trackMode       | 跟踪方式    | 必填           | 微信(字典值:WX)        | 需调字典：dictType=track_mode。                                                                                            |
| levelConcern    | 关注等级    | 必填           | B:一般关注(字典值:B) | 需调字典：dictType=level_concern。                                                                                         |
| remindFlag      | 是否开启提醒  | 必填           | 否(字典值:N)          | 需调字典：dictType=sys_yes_no。 当状态为 是(Y)时, 提醒日期和提醒时间必填                                                                    |
| estTime         | 预计签约时间  | 必填           | 当前时间          | 分析用户需求，若未获取到则默认为当前日期（不要与其他字段合并成一次多问）。格式严格为 ISO 8601 (yyyy-MM-dd'T'HH:mm:ss.SSSXXX，例如 2026-08-01T00:00:00.000+08:00)。 |
| estAmount       | 预计签约金额  | 必填           | 0元            | 必须是数字类型 (BigDecimal)，不可加引号。                                                              |
| signProbability | 签约概率    | 必填           | 中             | 需调字典：dictType=sign_probability。                                                                                      |
| riskContent     | 风险点     | 必填           | 无             | 分析需求，若未获取到则填写无。                                                                                                      |
| remindDate      | 提醒日期    | 按需(根据是否开启提醒)   |               | 分析需求或询问用户。                                                                                                           |
| time            | 提醒时间-钟点 | 按需(根据是否开启提醒)   | 上午9点          | 默认 09:00。                                                                                                            |
| remindTime      | 提醒时间-完整 | 按需(根据是否开启提醒) | 当前时间          | 由 remindDate + time 拼接。格式严格为 yyyy-MM-dd HH:mm (因后端该字段有 @JsonFormat 注解)。                                              |
| remindContent   | 提醒内容    | 按需(根据是否开启提醒)   |               | 分析需求，若未获取到则 ask_user 询问。                                                                                             |
| otherPeople     | 对方人员    | 非必填          |               | 文本输入，从材料提取。                                                                                                          |
| details         | 详细情况    | 非必填          |               | 分析需求，提取为富文本（建议包裹 <p> 标签）。                                                                                            |
| nextStepPlan    | 下一步计划   | 非必填          |               | 分析需求，没有则不传或传空字符串，若有则包裹 <p>。                                                                                          |

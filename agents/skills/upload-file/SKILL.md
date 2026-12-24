---
name: upload-file
name-cn: 附件上传
description: 处理用户上传的附件，调用系统文件上传接口获取文件ID，并格式化为 fileList 供主表单 Skill 绑定使用。
---

# 附件上传（upload-file）

## 适用场景
当用户在对话中上传了物理文件，且当前表单任务需要把文件作为附件提交时使用。
职责：工作区文件 → `upload_file` 工具 → 解析 fileId/fileName → 返回 `fileList` 给主表单 Skill。

## 连接信息
- **Token**: {token}

## 硬性规则（违反则任务失败）
1. **只用**工具 `upload_file`，不要用 `http_request` 拼 multipart。
2. **严禁**在 `headers` 里手写 `Content-Type`（工具会自动带 boundary）。
3. **禁止猜测**上传 URL；以本 Skill「接口定义」为准。
4. 投管必须：`file_field` = `files`；`fields.dataType` = 主表单「附件配置」里的业务类型（项目跟踪为 `deal_track`）。
5. 禁止把 `file_field` 写成 `file`；禁止用 `businessType` / `businessId` 代替 `dataType`。
6. 响应 JSON 的 `code` 必须为 `200` 且 `data` 含 `fileId` 才算成功；否则把 `msg` 原样告诉用户，不要假装已绑定。

## 核心工作流程
1. 从 `<attached_files>` 或工作区识别相对路径（聊天刚挂上的文件一般在根目录，如 `随函附件.txt`）。
2. 调用 `upload_file`（参数见下例）。
3. 从响应 `data[]` 取 `fileId`、`fileName`。
4. 组装并交接：`fileList: [{"id":"fileId","name":"fileName"}]`。

---

## 接口定义

### 文件上传接口（投管）
- **Method**: `POST`
- **URL**: `https://jbs-backend.example.com/file/fileBase/uploadJbs`
- **Headers**: `Authorization: {token}`（不要加 Content-Type）

| 参数名 | 类型 | 必填 | 说明 |
| :--- | :--- | :--- | :--- |
| `files` | File | 是 | 物理文件；可多文件（同字段名重复） |
| `dataType` | String | 是 | 业务类型，例如 `deal_track` |

**成功响应示例**：
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": [
    {
      "fileName": "随函附件.txt",
      "fileId": "5432e79f19364bdb95ff0d437db9a2c0"
    }
  ],
  "datas": {}
}
```

---

## 工具用法：`upload_file`（请原样按字段调用）

```json
{
  "url": "https://jbs-backend.example.com/file/fileBase/uploadJbs",
  "paths": ["随函附件.txt"],
  "file_field": "files",
  "fields": { "dataType": "deal_track" },
  "headers": { "Authorization": "{token}" }
}
```

- `url`：每次完整传入。
- `paths`：工作区相对路径，可多个，同一请求发出。
- `file_field`：投管必须为 `files`。
- `fields.dataType`：取主表单附件配置；其它系统字段名可能不同，但投管场景固定如上。

---

## 返回给主表单的数据结构

```json
{
  "upload_status": "success",
  "fileList": [
    {
      "id": "5432e79f19364bdb95ff0d437db9a2c0",
      "name": "随函附件.txt"
    }
  ]
}
```

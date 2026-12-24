package com.anxin.skill.controller;

import com.anxin.skill.service.ISkillService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

/**
 * 用户端技能接口（/api/skills/*）。
 */
@RestController
@RequestMapping("/api/skills")
public class SkillController extends BaseController {

    private final ISkillService skillService;

    /**
     * 构造注入技能服务。
     */
    public SkillController(ISkillService skillService) {
        this.skillService = skillService;
    }

    /**
     * 手动重载：扫描技能目录，同步元数据到 DB（管理后台亦可调用）。
     */
    @PostMapping("/reload")
    public AjaxResult<Void> reload() {
        skillService.reloadFromDirectory();
        return success();
    }

    /**
     * 获取 SKILL.md 全文，实时读文件。
     *
     * @param name 技能名
     * @return data.content 为 markdown 全文
     */
    @GetMapping("/get")
    public AjaxResult<Map<String, Object>> get(@RequestParam("name") String name) {
        return success(skillService.getSkillContent(name));
    }

    /**
     * 启停当前用户自己创建的技能。
     *
     * @param body name、action（enable/disable）
     */
    @PostMapping("/toggle")
    public AjaxResult<Void> toggle(@RequestBody Map<String, Object> body) {
        String name = body.get("name") == null ? null : String.valueOf(body.get("name"));
        String action = body.get("action") == null ? null : String.valueOf(body.get("action"));
        skillService.toggleUserCreatedSkill(name, action);
        return success();
    }

    /**
     * 保存技能内容（写文件 + 更新 DB + 加入我的技能）。
     *
     * @param body name、content 字段
     */
    @PostMapping("/save")
    public AjaxResult<Void> save(@RequestBody Map<String, Object> body) {
        String name = body.get("name") == null ? null : String.valueOf(body.get("name"));
        String content = body.get("content") == null ? null : String.valueOf(body.get("content"));
        skillService.saveSkill(name, content);
        return success();
    }

    /**
     * 用户端导入技能（二进制 body + X-Filename 头）。
     *
     * @param body     文件字节
     * @param filename 原始文件名
     * @return data.name 为导入后的技能名
     */
    @PostMapping(value = "/import", consumes = MediaType.ALL_VALUE)
    public AjaxResult<Map<String, Object>> importSkill(
        @RequestBody(required = false) byte[] body,
        @RequestHeader(value = "X-Filename", required = false) String filename) throws IOException {
        return success(skillService.importUserSkill(body, filename));
    }

    /**
     * 导出技能根目录下全部文件为 zip 附件流。
     */
    @GetMapping("/export-zip")
    public void exportZip(HttpServletResponse response) throws IOException {
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition", "attachment; filename=skills-export.zip");
        skillService.exportZip(response.getOutputStream());
        response.flushBuffer();
    }

    /**
     * 导出当前用户创建的技能为 zip（我的技能 → 导出）。
     */
    @GetMapping("/export-my")
    public void exportMyZip(HttpServletResponse response) throws IOException {
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition", "attachment; filename=my-skills.zip");
        skillService.exportUserCreatedZip(response.getOutputStream());
        response.flushBuffer();
    }
}

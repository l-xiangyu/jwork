package com.anxin.skill.controller;

import com.anxin.skill.service.ISkillService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

/**
 * 管理端技能接口（/api/admin/skills/*）。
 */
@RestController
@RequestMapping("/api/admin/skills")
public class SkillAdminController extends BaseController {

    private final ISkillService skillService;

    /**
     * 构造注入技能服务。
     */
    public SkillAdminController(ISkillService skillService) {
        this.skillService = skillService;
    }

    /**
     * 管理端技能列表（仅系统内置），可选按 status 过滤。
     *
     * @param status 可选：active / inactive
     * @return data.skills 列表
     */
    @GetMapping
    public AjaxResult<Map<String, Object>> list(@RequestParam(value = "status", required = false) String status) {
        return success(skillService.listAdminSkills(status));
    }

    /**
     * 删除技能（系统内置不可删）。
     *
     * @param body 含 name 字段
     */
    @PostMapping("/delete")
    public AjaxResult<Void> delete(@RequestBody Map<String, Object> body) {
        String name = body.get("name") == null ? null : String.valueOf(body.get("name"));
        skillService.deleteSkill(name);
        return success();
    }

    /**
     * 启停技能。
     *
     * @param body 含 name、action（enable/disable）
     */
    @PostMapping("/toggle")
    public AjaxResult<Void> toggle(@RequestBody Map<String, Object> body) {
        String name = body.get("name") == null ? null : String.valueOf(body.get("name"));
        String action = body.get("action") == null ? null : String.valueOf(body.get("action"));
        skillService.toggleSkill(name, action);
        return success();
    }

    /**
     * 管理端 multipart 导入（.md / .zip），标记为 system 来源。
     *
     * @param file 上传文件
     * @return data.name 导入技能名
     */
    @PostMapping("/import")
    public AjaxResult<Map<String, Object>> importSkill(@RequestParam("file") MultipartFile file) throws IOException {
        String name = skillService.importAdminSkill(file);
        Map<String, Object> data = Map.of("name", name);
        return success(data);
    }
}

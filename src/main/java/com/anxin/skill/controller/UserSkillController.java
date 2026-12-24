package com.anxin.skill.controller;

import com.anxin.skill.service.ISkillService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 用户技能关联接口（/api/user/skills）。
 * <p>
 * 记录用户从技能库「添加」到「我的技能」的关系，对应表 ai_user_skill。
 */
@RestController
@RequestMapping("/api/user/skills")
public class UserSkillController extends BaseController {

    private final ISkillService skillService;

    /**
     * 构造注入技能服务。
     */
    public UserSkillController(ISkillService skillService) {
        this.skillService = skillService;
    }

    /**
     * 查询当前用户已添加的技能名列表。
     *
     * @return data.skills 数组，元素含 skillName
     */
    @GetMapping
    public AjaxResult<Map<String, Object>> list() {
        return success(skillService.listUserSkills());
    }

    /**
     * 添加或移除用户技能关联。
     *
     * @param body skillName、action（add/remove）
     */
    @PostMapping
    public AjaxResult<Void> update(@RequestBody Map<String, Object> body) {
        String skillName = body.get("skillName") == null ? null : String.valueOf(body.get("skillName"));
        String action = body.get("action") == null ? null : String.valueOf(body.get("action"));
        skillService.updateUserSkill(skillName, action);
        return success();
    }
}

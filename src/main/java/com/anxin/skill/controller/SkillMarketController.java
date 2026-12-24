package com.anxin.skill.controller;

import com.anxin.skill.domain.vo.SkillMarketItemVO;
import com.anxin.skill.service.ISkillService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 技能市场接口（GET /api/skillmarket）。
 */
@RestController
@RequestMapping("/api")
public class SkillMarketController extends BaseController {

    private final ISkillService skillService;

    /**
     * 构造注入技能服务。
     */
    public SkillMarketController(ISkillService skillService) {
        this.skillService = skillService;
    }

    /**
     * 技能市场列表：内置目录技能 + 当前用户创建的技能。
     * <p>
     * 前端技能库页仅展示 {@code source=system}；「我创建的」展示 {@code source=user}。
     *
     * @return 市场条目列表
     */
    @GetMapping("/skillmarket")
    public AjaxResult<List<SkillMarketItemVO>> marketplace() {
        List<SkillMarketItemVO> items = skillService.listMarketplace();
        return success(items);
    }
}

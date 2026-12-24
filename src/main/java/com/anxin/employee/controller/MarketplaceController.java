package com.anxin.employee.controller;

import com.anxin.employee.domain.vo.MarketplaceItemVO;
import com.anxin.employee.service.IEmployeeService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 员工市场接口。
 */
@RestController
@RequestMapping("/api")
public class MarketplaceController extends BaseController {

    private final IEmployeeService employeeService;

    /**
     * 构造注入员工服务。
     */
    public MarketplaceController(IEmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    /**
     * 获取员工市场列表（仅内置且已发布）。
     *
     * @return 市场条目列表
     */
    @GetMapping("/marketplace")
    public AjaxResult<List<MarketplaceItemVO>> marketplace() {
        List<MarketplaceItemVO> items = employeeService.listMarketplace();
        return success(items);
    }

    /**
     * 获取当前用户雇佣的生效员工（内置已发布 + 自己创建且已发布）。
     *
     * @return 可用员工列表
     */
    @GetMapping("/employees/hired")
    public AjaxResult<List<MarketplaceItemVO>> hired() {
        List<MarketplaceItemVO> items = employeeService.listHiredEmployees();
        return success(items);
    }
}

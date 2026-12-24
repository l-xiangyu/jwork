package com.anxin.employee.controller;

import com.anxin.employee.service.IEmployeeService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 自定义员工管理接口。
 */
@RestController
@RequestMapping("/api/admin/employees")
public class EmployeeAdminController extends BaseController {

    private final IEmployeeService employeeService;

    /**
     * 构造注入员工服务。
     */
    public EmployeeAdminController(IEmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    /**
     * 查询自定义员工列表。
     *
     * @return employees 列表
     */
    @GetMapping("/list")
    public AjaxResult<Map<String, Object>> list() {
        Map<String, Object> data = new HashMap<>();
        data.put("employees", employeeService.listCustomEmployees());
        return success(data);
    }

    /**
     * 创建自定义员工。
     *
     * @param body 员工信息（name、title、desc、skills、version、action 等）
     * @return 新建结果（agentCode、name、employeeStatus）
     */
    @PostMapping("/create")
    public AjaxResult<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return success(employeeService.createEmployee(body));
    }

    /**
     * 更新自定义员工。
     *
     * @param body 员工信息（id/code、name、title、desc、skills、version、action 等）
     * @return 操作结果
     */
    @PostMapping("/update")
    public AjaxResult<Void> update(@RequestBody Map<String, Object> body) {
        employeeService.updateEmployee(body);
        return success();
    }

    /**
     * 逻辑删除自定义员工。
     *
     * @param body 含 id 或 code/agentCode
     * @return 操作结果
     */
    @PostMapping("/delete")
    public AjaxResult<Void> delete(@RequestBody Map<String, Object> body) {
        employeeService.deleteEmployee(body);
        return success();
    }

    /**
     * 发布或下架自定义员工。
     *
     * @param body 含 agentCode、action（published/deprecate）等
     * @return 操作结果
     */
    @PostMapping("/publish")
    public AjaxResult<Void> publish(@RequestBody Map<String, Object> body) {
        employeeService.publishEmployee(body);
        return success();
    }
}

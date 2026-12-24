package com.anxin.employee.controller;

import com.anxin.employee.service.IEmployeeService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 系统 Agent 管理接口。
 */
@RestController
@RequestMapping("/api/admin/agents")
public class AgentAdminController extends BaseController {

    private final IEmployeeService employeeService;

    /**
     * 构造注入员工服务。
     */
    public AgentAdminController(IEmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    /**
     * 查询系统 Agent 列表，支持按发布方和状态过滤。
     *
     * @param publisher 发布方（可选，默认 system）
     * @param status    状态（可选）
     * @return agents 列表
     */
    @GetMapping
    public AjaxResult<Map<String, Object>> list(@RequestParam(required = false) String publisher,
                                                @RequestParam(required = false) String status) {
        Map<String, Object> data = new HashMap<>();
        data.put("agents", employeeService.listSystemAgents(publisher, status));
        return success(data);
    }

    /**
     * 更新系统 Agent 状态（发布/下架）。
     *
     * @param body 请求体：action（publish/deprecate）、agentCode
     * @return 操作结果
     */
    @PostMapping
    public AjaxResult<Void> updateStatus(@RequestBody Map<String, Object> body) {
        String action = body.get("action") == null ? "" : String.valueOf(body.get("action"));
        String agentCode = body.get("agentCode") == null ? "" : String.valueOf(body.get("agentCode"));
        employeeService.updateSystemAgentStatus(action, agentCode);
        return success();
    }
}

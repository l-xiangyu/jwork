package com.anxin.employee.service;

import com.anxin.employee.domain.vo.AgentAdminItemVO;
import com.anxin.employee.domain.vo.EmployeeItemVO;
import com.anxin.employee.domain.vo.MarketplaceItemVO;

import java.util.List;
import java.util.Map;

/**
 * 员工市场与管理服务。
 */
public interface IEmployeeService {

    /**
     * 查询员工市场列表（仅内置且已发布，全员可见）。
     *
     * @return 市场条目列表
     */
    List<MarketplaceItemVO> listMarketplace();

    /**
     * 查询当前用户雇佣的生效员工（内置已发布 + 自己创建且已发布）。
     *
     * @return 可用员工列表
     */
    List<MarketplaceItemVO> listHiredEmployees();

    /**
     * 查询当前用户创建的自定义员工（仅创建者可见）。
     *
     * @return 自定义员工列表
     */
    List<EmployeeItemVO> listCustomEmployees();

    /**
     * 创建自定义员工（同时写入 config 与 publish 表）。
     *
     * @param body 请求体（name、title、desc、skills、version、action 等）
     * @return 新建结果（agentCode、name、employeeStatus）
     */
    Map<String, Object> createEmployee(Map<String, Object> body);

    /**
     * 更新自定义员工信息。
     *
     * @param body 请求体（id/code、name、title、desc、skills、version、action 等）
     */
    void updateEmployee(Map<String, Object> body);

    /**
     * 逻辑删除自定义员工。
     *
     * @param body 请求体（id 或 code/agentCode）
     */
    void deleteEmployee(Map<String, Object> body);

    /**
     * 发布或下架自定义员工。
     *
     * @param body 请求体（agentCode、action、name、title、desc、skills 等）
     */
    void publishEmployee(Map<String, Object> body);

    /**
     * 查询系统 Agent 管理列表。
     *
     * @param publisher 发布方过滤（默认 system）
     * @param status    状态过滤（published/deprecated 等，可空）
     * @return 系统 Agent 列表
     */
    List<AgentAdminItemVO> listSystemAgents(String publisher, String status);

    /**
     * 更新系统 Agent 发布状态（发布/下架）。
     *
     * @param action    操作：publish / deprecate
     * @param agentCode Agent 编码
     */
    void updateSystemAgentStatus(String action, String agentCode);
}

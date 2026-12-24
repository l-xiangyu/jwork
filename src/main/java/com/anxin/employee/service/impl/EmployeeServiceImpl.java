package com.anxin.employee.service.impl;

import com.anxin.common.utils.JsonUtils;
import com.anxin.employee.domain.AiAgentConfig;
import com.anxin.employee.domain.AiAgentPublish;
import com.anxin.employee.domain.dto.EmployeeMarketRow;
import com.anxin.employee.domain.vo.AgentAdminItemVO;
import com.anxin.employee.domain.vo.EmployeeItemVO;
import com.anxin.employee.domain.vo.MarketplaceItemVO;
import com.anxin.employee.mapper.AiAgentConfigMapper;
import com.anxin.employee.mapper.AiAgentPublishMapper;
import com.anxin.employee.service.IEmployeeService;
import com.anxin.employee.support.EmployeeCodeGenerator;
import com.anxin.employee.support.EmployeeUserContext;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 员工市场与管理服务实现。
 */
@Service
public class EmployeeServiceImpl implements IEmployeeService {

    /** 自定义员工发布方标识 */
    private static final String PUBLISHER_CUSTOM = "custom";
    /** 用户创建来源 */
    private static final String SOURCE_USER = "user";
    /** 系统内置来源 */
    private static final String SOURCE_SYSTEM = "system";

    private final AiAgentConfigMapper agentConfigMapper;
    private final AiAgentPublishMapper agentPublishMapper;

    /**
     * 构造注入 Mapper 依赖。
     */
    public EmployeeServiceImpl(AiAgentConfigMapper agentConfigMapper,
                               AiAgentPublishMapper agentPublishMapper) {
        this.agentConfigMapper = agentConfigMapper;
        this.agentPublishMapper = agentPublishMapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MarketplaceItemVO> listMarketplace() {
        List<MarketplaceItemVO> result = new ArrayList<>();
        // 仅返回内置且已发布的员工（全员可见）
        List<EmployeeMarketRow> employeeMarketRows = agentConfigMapper.selectMarketplaceItems();
        if (employeeMarketRows != null && !employeeMarketRows.isEmpty()) {
            for (EmployeeMarketRow row : employeeMarketRows) {
                result.add(toMarketplaceItem(row));
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MarketplaceItemVO> listHiredEmployees() {
        List<MarketplaceItemVO> result = new ArrayList<>();
        // 内置已发布（全员可用）
        for (EmployeeMarketRow row : agentConfigMapper.selectMarketplaceItems()) {
            result.add(toMarketplaceItem(row));
        }
        // 当前用户自己创建且已发布
        String userId = EmployeeUserContext.currentUserId();
        for (EmployeeMarketRow row : agentConfigMapper.selectPublishedCustomByCreator(userId)) {
            result.add(toMarketplaceItem(row));
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EmployeeItemVO> listCustomEmployees() {
        List<EmployeeItemVO> items = new ArrayList<>();
        // 仅当前用户创建的自定义员工
        String userId = EmployeeUserContext.currentUserId();
        List<EmployeeMarketRow> employeeMarketRows = agentConfigMapper.selectCustomEmployees(userId);
        if (employeeMarketRows != null && !employeeMarketRows.isEmpty()) {
            for (EmployeeMarketRow row : employeeMarketRows) {
                items.add(toEmployeeItem(row));
            }
        }
        return items;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public Map<String, Object> createEmployee(Map<String, Object> body) {
        String name = text(body.get("name"));
        if (name.isBlank()) {
            throw new ServiceException(400, "员工名称必填");
        }
        String title = text(body.get("title"));
        // desc 可能是 Tiptap JSON，需提取纯文本
        String desc = JsonUtils.extractTextContent(text(body.get("desc")));
        List<String> skills = toStringList(body.get("skills"));
        String version = text(body.get("version"));
        if (version.isBlank()) {
            version = "1.0.0";
        }
        // action=published 时立即发布，否则存草稿
        boolean publishNow = "published".equals(text(body.get("action")));
        String publishStatus = publishNow ? "published" : "draft";
        String configStatus = publishNow ? "active" : "inactive";

        // 根据名称生成唯一 agentCode
        String agentCode = EmployeeCodeGenerator.generate(name);
        // 继承 magic Agent 的 tools 配置作为默认工具集
        String tools = resolveDefaultTools();

        // 写入 ai_agent_config
        AiAgentConfig config = new AiAgentConfig();
        config.setId(UUID.randomUUID().toString());
        config.setCode(agentCode);
        config.setName(name);
        config.setSource(SOURCE_USER);
        config.setTools(tools);
        config.setSkills(JsonUtils.toJsonStringList(skills));
        config.setWorkspaceSkillsAll(1);
        config.setRole(buildRole(name, title));
        config.setBaseInstructions(buildInstructions(name, desc));
        config.setPromptSegmentsCode("[]");
        config.setMcpEnabled(0);
        config.setStatus(configStatus);
        String userId = EmployeeUserContext.currentUserId();
        config.setCreateBy(userId);
        config.setUpdateBy(userId);
        agentConfigMapper.insert(config);

        // 写入 ai_agent_publish
        AiAgentPublish publish = new AiAgentPublish();
        publish.setId(UUID.randomUUID().toString());
        publish.setAgentCode(agentCode);
        publish.setAgentName(name);
        publish.setVersion(version);
        publish.setDescription(desc.isBlank() ? "自定义员工" : desc);
        publish.setStatus(publishStatus);
        publish.setPublisher(PUBLISHER_CUSTOM);
        publish.setCreateBy(userId);
        publish.setUpdateBy(userId);
        agentPublishMapper.insert(publish);

        Map<String, Object> data = new HashMap<>();
        data.put("agentCode", agentCode);
        data.put("name", name);
        data.put("employeeStatus", publishStatus);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void updateEmployee(Map<String, Object> body) {
        // 支持 code/agentCode 或 id 定位员工
        String code = firstNonBlank(
            text(body.get("code")),
            text(body.get("agentCode"))
        );
        String id = text(body.get("id"));
        if (code.isBlank() && !id.isBlank()) {
            AiAgentPublish publish = agentPublishMapper.selectById(id);
            if (publish == null) {
                throw new ServiceException(404, "员工不存在");
            }
            code = publish.getAgentCode();
        }
        if (code.isBlank()) {
            throw new ServiceException(400, "缺少 id 或 code");
        }

        AiAgentConfig existing = agentConfigMapper.selectByCode(code);
        if (existing == null) {
            throw new ServiceException(404, "员工不存在");
        }
        assertCustomEmployeeOwner(existing);

        String name = text(body.get("name"));
        if (name.isBlank()) {
            name = existing.getName();
        }
        String title = text(body.get("title"));
        String desc = JsonUtils.extractTextContent(text(body.get("desc")));
        // 未传 skills 时保留原值
        List<String> skills = body.containsKey("skills")
            ? toStringList(body.get("skills"))
            : JsonUtils.parseStringList(existing.getSkills());
        String version = text(body.get("version"));
        if (version.isBlank()) {
            version = "1.0.0";
        }
        String action = text(body.get("action"));
        String publishStatus = "published".equals(action) ? "published" : "draft";
        String configStatus = "published".equals(action) ? "active" : "inactive";

        // 更新 config（tools 沿用原值，prompt 片段沿用原值）
        AiAgentConfig config = new AiAgentConfig();
        config.setCode(code);
        config.setName(name);
        config.setTools(existing.getTools());
        config.setSkills(JsonUtils.toJsonStringList(skills));
        config.setWorkspaceSkillsAll(existing.getWorkspaceSkillsAll());
        config.setRole(buildRole(name, title));
        config.setBaseInstructions(buildInstructions(name, desc));
        config.setPromptSegmentsCode(existing.getPromptSegmentsCode());
        config.setStatus(configStatus);
        config.setUpdateBy(EmployeeUserContext.currentUserId());
        agentConfigMapper.updateByCode(config);

        // 同步更新 publish 记录
        AiAgentPublish publish = agentPublishMapper.selectByAgentCode(code);
        if (publish != null) {
            publish.setAgentName(name);
            publish.setVersion(version);
            publish.setDescription(desc.isBlank() ? publish.getDescription() : desc);
            publish.setStatus(publishStatus);
            publish.setUpdateBy(EmployeeUserContext.currentUserId());
            agentPublishMapper.updateByAgentCode(publish);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void deleteEmployee(Map<String, Object> body) {
        String code = firstNonBlank(
            text(body.get("code")),
            text(body.get("agentCode"))
        );
        String id = text(body.get("id"));
        if (code.isBlank() && !id.isBlank()) {
            AiAgentPublish publish = agentPublishMapper.selectById(id);
            if (publish != null) {
                code = publish.getAgentCode();
            }
        }
        if (!code.isBlank()) {
            AiAgentConfig existing = agentConfigMapper.selectByCode(code);
            if (existing != null) {
                assertCustomEmployeeOwner(existing);
            }
            // 按 code 同时逻辑删除 config 与 publish
            agentConfigMapper.logicalDeleteByCode(code);
            agentPublishMapper.logicalDeleteByAgentCode(code);
        }
        if (code.isBlank() && !id.isBlank()) {
            // 按 id 逻辑删除 publish（code 未知时仅删 publish 记录）
            agentPublishMapper.logicalDeleteById(id);
        }
        if (code.isBlank() && id.isBlank()) {
            throw new ServiceException(400, "缺少 id 或 code");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void publishEmployee(Map<String, Object> body) {
        String agentCode = text(body.get("agentCode"));
        if (agentCode.isBlank()) {
            throw new ServiceException(400, "缺少 agentCode");
        }
        String action = text(body.get("action"));
        // 下架：publish 标 deprecated，config 标 inactive
        if ("deprecate".equals(action)) {
            AiAgentConfig existing = agentConfigMapper.selectByCode(agentCode);
            if (existing != null) {
                assertCustomEmployeeOwner(existing);
            }
            agentPublishMapper.updateStatusByAgentCode(agentCode, "deprecated");
            agentConfigMapper.updateStatusByCode(agentCode, "inactive");
            return;
        }

        AiAgentConfig existing = agentConfigMapper.selectByCode(agentCode);
        if (existing == null) {
            throw new ServiceException(404, "员工不存在");
        }
        assertCustomEmployeeOwner(existing);

        String name = text(body.get("name"));
        if (name.isBlank()) {
            name = existing.getName();
        }
        String title = text(body.get("title"));
        String desc = JsonUtils.extractTextContent(text(body.get("desc")));
        List<String> skills = body.containsKey("skills")
            ? toStringList(body.get("skills"))
            : JsonUtils.parseStringList(existing.getSkills());

        // 发布：更新 config 为 active 并同步内容
        AiAgentConfig config = new AiAgentConfig();
        config.setCode(agentCode);
        config.setName(name);
        config.setTools(existing.getTools());
        config.setSkills(JsonUtils.toJsonStringList(skills));
        config.setWorkspaceSkillsAll(existing.getWorkspaceSkillsAll());
        config.setRole(buildRole(name, title));
        config.setBaseInstructions(buildInstructions(name, desc));
        config.setPromptSegmentsCode(existing.getPromptSegmentsCode());
        config.setStatus("active");
        config.setUpdateBy(EmployeeUserContext.currentUserId());
        agentConfigMapper.updateByCode(config);
        agentPublishMapper.updateStatusByAgentCode(agentCode, "published");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AgentAdminItemVO> listSystemAgents(String publisher, String status) {
        // 默认只查 system 来源
        String publisherFilter = publisher == null || publisher.isBlank() ? SOURCE_SYSTEM : publisher;
        return agentConfigMapper.selectSystemAgents(publisherFilter, status);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void updateSystemAgentStatus(String action, String agentCode) {
        if (agentCode == null || agentCode.isBlank()) {
            throw new ServiceException(400, "缺少 agentCode");
        }
        AiAgentConfig config = agentConfigMapper.selectByCode(agentCode);
        // 仅允许操作系统内置 Agent
        if (config == null || !SOURCE_SYSTEM.equals(config.getSource())) {
            throw new ServiceException(404, "系统 Agent 不存在");
        }
        if ("deprecate".equals(action)) {
            agentConfigMapper.updateStatusByCode(agentCode, "inactive");
            AiAgentPublish publish = agentPublishMapper.selectByAgentCode(agentCode);
            if (publish != null) {
                agentPublishMapper.updateStatusByAgentCode(agentCode, "deprecated");
            }
            return;
        }
        if ("publish".equals(action)) {
            agentConfigMapper.updateStatusByCode(agentCode, "active");
            AiAgentPublish publish = agentPublishMapper.selectByAgentCode(agentCode);
            if (publish != null) {
                // 已有发布记录则更新状态
                agentPublishMapper.updateStatusByAgentCode(agentCode, "published");
            } else {
                // 无发布记录则补建一条
                AiAgentPublish created = new AiAgentPublish();
                created.setId(UUID.randomUUID().toString());
                created.setAgentCode(agentCode);
                created.setAgentName(config.getName());
                created.setVersion("1.0.0");
                created.setDescription("");
                created.setStatus("published");
                created.setPublisher(SOURCE_SYSTEM);
                created.setCreateBy("system");
                created.setUpdateBy("system");
                agentPublishMapper.insert(created);
            }
        }
    }

    /**
     * 校验自定义员工是否属于当前用户（内置员工跳过）。
     */
    private void assertCustomEmployeeOwner(AiAgentConfig config) {
        if (!SOURCE_USER.equals(config.getSource())) {
            return;
        }
        String owner = config.getCreateBy();
        if (owner == null || owner.isBlank()) {
            owner = EmployeeUserContext.DEFAULT_USER_ID;
        }
        // 历史数据 create_by='user' 视为默认用户 1
        if (EmployeeUserContext.DEFAULT_USER_ID.equals(EmployeeUserContext.currentUserId())
            && "user".equals(owner)) {
            return;
        }
        if (!EmployeeUserContext.currentUserId().equals(owner)) {
            throw new ServiceException(403, "无权操作该员工");
        }
    }

    /**
     * 将查询行转为自定义员工列表 VO。
     *
     * @param row DB 联表查询行
     * @return 前端列表项
     */
    private EmployeeItemVO toEmployeeItem(EmployeeMarketRow row) {
        EmployeeItemVO item = new EmployeeItemVO();
        item.setId(row.getId());
        item.setAgentCode(row.getAgentCode());
        item.setName(row.getName());
        item.setRole(row.getRole());
        item.setTitle(parseRoleTitle(row.getRole(), row.getName()));
        item.setDescription(sanitizeDescription(row.getDescription(), row.getName()));
        item.setVersion(row.getVersion());
        item.setSkills(JsonUtils.parseStringList(row.getSkills()));
        item.setStatus(row.getStatus());
        item.setPublisher(row.getPublisher());
        return item;
    }

    /**
     * 从 role 文案解析用户填写的角色标题。
     */
    private static String parseRoleTitle(String role, String name) {
        if (role == null || name == null || name.isBlank()) {
            return "";
        }
        String prefix = "你是" + name + "，";
        if (role.startsWith(prefix) && role.endsWith("。")) {
            return role.substring(prefix.length(), role.length() - 1);
        }
        return "";
    }

    /**
     * 过滤系统默认描述，避免回填到表单描述框。
     */
    private static String sanitizeDescription(String description, String name) {
        if (description == null || description.isBlank()) {
            return "";
        }
        String defaultText = "你是一个" + name + "，请根据用户需求提供帮助。";
        if (defaultText.equals(description)) {
            return "";
        }
        return description;
    }

    /**
     * 将查询行转为市场列表 VO。
     *
     * @param row DB 联表查询行
     * @return 市场条目
     */
    private MarketplaceItemVO toMarketplaceItem(EmployeeMarketRow row) {
        MarketplaceItemVO item = new MarketplaceItemVO();
        item.setId(row.getId());
        item.setCode(row.getAgentCode());
        item.setName(row.getName());
        item.setIcon(row.getIcon());
        item.setDesc(row.getItemDesc());
        item.setSkills(JsonUtils.parseStringList(row.getSkills()));
        item.setBuiltin(SOURCE_SYSTEM.equals(row.getPublisher()));
        item.setStatus(row.getStatus());
        return item;
    }

    /**
     * 从库内任一启用员工读取非空 tools JSON（优先 system），不写死员工 code。
     *
     * @return tools JSON 文本
     */
    private String resolveDefaultTools() {
        List<AiAgentConfig> agents = agentConfigMapper.selectActiveAgents();
        if (agents != null) {
            String systemTools = null;
            String anyTools = null;
            for (AiAgentConfig agent : agents) {
                if (agent == null) {
                    continue;
                }
                String tools = agent.getTools();
                if (tools == null || tools.isBlank() || "[]".equals(tools.trim())) {
                    continue;
                }
                if (anyTools == null) {
                    anyTools = tools;
                }
                if (SOURCE_SYSTEM.equalsIgnoreCase(agent.getSource())) {
                    systemTools = tools;
                    break;
                }
            }
            if (systemTools != null) {
                return systemTools;
            }
            if (anyTools != null) {
                return anyTools;
            }
        }
        return "[]";
    }

    /**
     * 根据名称和职称生成角色描述。
     *
     * @param name  员工名称
     * @param title 职称（可空）
     * @return 角色 prompt 片段
     */
    private static String buildRole(String name, String title) {
        if (title != null && !title.isBlank()) {
            return "你是" + name + "，" + title + "。";
        }
        return "你是" + name + "。";
    }

    /**
     * 生成基础指令；desc 为空时使用默认模板。
     *
     * @param name 员工名称
     * @param desc 用户描述（可空）
     * @return 基础指令文本
     */
    private static String buildInstructions(String name, String desc) {
        if (desc != null && !desc.isBlank()) {
            return desc;
        }
        return "你是一个" + name + "，请根据用户需求提供帮助。";
    }

    /**
     * 将请求体中的 skills 字段转为字符串列表。
     *
     * @param value 可能是 List 或 null
     * @return 字符串列表
     */
    @SuppressWarnings("unchecked")
    private static List<String> toStringList(Object value) {
        if (value == null) {
            return JsonUtils.emptyStringList();
        }
        if (value instanceof List<?> list) {
            List<String> result = new ArrayList<>();
            for (Object item : list) {
                if (item != null) {
                    result.add(String.valueOf(item));
                }
            }
            return result;
        }
        return JsonUtils.emptyStringList();
    }

    /**
     * 安全取字符串并 trim。
     *
     * @param value 任意对象
     * @return 非 null 字符串
     */
    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    /**
     * 返回第一个非空字符串。
     *
     * @param first  优先值
     * @param second 备选值
     * @return 非空字符串或空串
     */
    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second == null ? "" : second;
    }
}

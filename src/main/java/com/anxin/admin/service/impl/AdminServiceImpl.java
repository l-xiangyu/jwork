package com.anxin.admin.service.impl;

import com.anxin.admin.domain.AiChatModelConfig;
import com.anxin.admin.domain.vo.AuditLogItemVO;
import com.anxin.admin.domain.vo.ModelItemVO;
import com.anxin.admin.mapper.AiChatModelConfigMapper;
import com.anxin.admin.service.IAdminService;
import com.anxin.agent.engine.domain.AiAuditLog;
import com.anxin.agent.engine.mapper.AiAuditLogMapper;
import com.anxin.agent.loader.AgentLoader;
import com.anxin.auth.utils.UserUtils;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import com.github.pagehelper.Page;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 管理后台服务实现。
 */
@Service
public class AdminServiceImpl implements IAdminService {

    private static final Set<String> PROVIDER_TYPES = Set.of(
            "openai-compatible", "anthropic", "mock");

    private final AiChatModelConfigMapper modelMapper;
    private final AiAuditLogMapper auditLogMapper;
    private final AgentLoader agentLoader;

    public AdminServiceImpl(AiChatModelConfigMapper modelMapper,
                            AiAuditLogMapper auditLogMapper,
                            AgentLoader agentLoader) {
        this.modelMapper = modelMapper;
        this.auditLogMapper = auditLogMapper;
        this.agentLoader = agentLoader;
    }

    @Override
    public List<ModelItemVO> listModels(String status) {
        UserUtils.requireSuperAdmin();
        List<AiChatModelConfig> rows = modelMapper.selectList(blankToNull(status));
        List<ModelItemVO> list = new ArrayList<>(rows.size());
        for (AiChatModelConfig row : rows) {
            list.add(toVo(row));
        }
        return list;
    }

    @Override
    public ModelItemVO createModel(Map<String, Object> body) {
        UserUtils.requireSuperAdmin();
        if (body == null) {
            throw new ServiceException(400, "缺少请求体");
        }
        String name = requiredStr(body, "name");
        String providerType = normalizeProviderType(firstNonBlank(
                str(body.get("providerType")),
                str(body.get("provider"))));
        String baseUrl = nullableStr(body.get("baseUrl"));
        String status = strOrDefault(body.get("status"), "active");
        validateStatus(status);

        if (modelMapper.selectActiveByName(name) != null) {
            throw new ServiceException(400, "模型已存在: " + name);
        }

        String userId = UserUtils.getUserId();
        Date now = new Date();
        AiChatModelConfig row = new AiChatModelConfig();
        row.setId(UUID.randomUUID().toString());
        row.setName(name);
        row.setProviderType(providerType);
        row.setBaseUrl(baseUrl);
        row.setStatus(status);
        row.setCreateBy(userId);
        row.setUpdateBy(userId);
        row.setCreateTime(now);
        row.setUpdateTime(now);
        row.setDelFlag("0");
        modelMapper.insert(row);
        return toVo(row);
    }

    @Override
    public void updateModel(Map<String, Object> body) {
        UserUtils.requireSuperAdmin();
        if (body == null) {
            throw new ServiceException(400, "缺少请求体");
        }
        String id = requiredStr(body, "id");
        AiChatModelConfig row = modelMapper.selectById(id);
        if (row == null) {
            throw new ServiceException(404, "模型不存在: " + id);
        }

        if (body.containsKey("name")) {
            String name = requiredStr(body, "name");
            AiChatModelConfig conflict = modelMapper.selectActiveByName(name);
            if (conflict != null && !id.equals(conflict.getId())) {
                throw new ServiceException(400, "模型名已存在: " + name);
            }
            row.setName(name);
        }
        if (body.containsKey("providerType") || body.containsKey("provider")) {
            row.setProviderType(normalizeProviderType(firstNonBlank(
                    str(body.get("providerType")),
                    str(body.get("provider")))));
        }
        if (body.containsKey("baseUrl")) {
            row.setBaseUrl(nullableStr(body.get("baseUrl")));
        }
        if (body.containsKey("status")) {
            String status = requiredStr(body, "status");
            validateStatus(status);
            row.setStatus(status);
        }
        row.setUpdateBy(UserUtils.getUserId());
        row.setUpdateTime(new Date());
        modelMapper.updateById(row);
    }

    @Override
    public void deleteModel(Map<String, Object> body) {
        UserUtils.requireSuperAdmin();
        if (body == null) {
            throw new ServiceException(400, "缺少请求体");
        }
        String id = requiredStr(body, "id");
        AiChatModelConfig row = modelMapper.selectById(id);
        if (row == null) {
            throw new ServiceException(404, "模型不存在: " + id);
        }
        // 释放 uk(name, del_flag)：若已有同名软删行，先改名
        modelMapper.renameDeletedConflict(row.getName(),
                row.getName() + "__deleted__" + System.currentTimeMillis());
        int n = modelMapper.softDeleteById(id, UserUtils.getUserId());
        if (n == 0) {
            throw new ServiceException(404, "模型不存在: " + id);
        }
    }

    @Override
    public Map<String, Object> systemInfo() {
        UserUtils.requireSuperAdmin();
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("model", Config.LLM_MODEL);
        info.put("baseUrl", Config.LLM_BASE_URL);
        String apiKey = Config.LLM_API_KEY;
        info.put("apiKeySet", apiKey != null && !apiKey.isBlank());
        info.put("timeout", Config.LLM_TIMEOUT_SECONDS);
        info.put("rpmLimit", Config.RPM_LIMIT);
        info.put("agentCount", agentLoader != null ? agentLoader.getAgentCount() : 0);
        info.put("compressMsgThreshold", Config.COMPRESS_MSG_THRESHOLD);
        info.put("compressTokenThreshold", Config.COMPRESS_TOKEN_THRESHOLD);
        info.put("compressKeepRecent", Config.COMPRESS_KEEP_RECENT);
        return info;
    }

    @Override
    public List<AuditLogItemVO> listAuditLogs(String action, String targetType, String status) {
        UserUtils.requireSuperAdmin();
        List<AiAuditLog> rows = auditLogMapper.selectPage(
                blankToNull(action), blankToNull(targetType), blankToNull(status));
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        List<AuditLogItemVO> list = new ArrayList<>(rows.size());
        for (AiAuditLog row : rows) {
            AuditLogItemVO vo = new AuditLogItemVO();
            vo.setId(row.getId());
            vo.setAction(row.getAction());
            vo.setOperator(row.getOperator());
            vo.setTargetType(row.getTargetType());
            vo.setTargetId(row.getTargetId());
            vo.setDetail(row.getDetail());
            vo.setIpAddress(row.getIpAddress());
            vo.setStatus(row.getStatus());
            if (row.getCreatedAt() != null) {
                vo.setCreatedAt(fmt.format(row.getCreatedAt()));
            }
            list.add(vo);
        }
        // PageHelper 的 select 结果是 Page；拷成 ArrayList 会丢掉 total，翻页失效
        if (rows instanceof Page) {
            Page<AiAuditLog> src = (Page<AiAuditLog>) rows;
            Page<AuditLogItemVO> page = new Page<>(src.getPageNum(), src.getPageSize());
            page.setTotal(src.getTotal());
            page.addAll(list);
            return page;
        }
        return list;
    }

    private static ModelItemVO toVo(AiChatModelConfig row) {
        ModelItemVO vo = new ModelItemVO();
        vo.setId(row.getId());
        vo.setName(row.getName());
        vo.setProvider(row.getProviderType());
        vo.setBaseUrl(row.getBaseUrl());
        vo.setStatus(row.getStatus());
        return vo;
    }

    private static String normalizeProviderType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException(400, "缺少 providerType");
        }
        String type = raw.trim().toLowerCase(Locale.ROOT);
        if (!PROVIDER_TYPES.contains(type)) {
            throw new ServiceException(400,
                    "不支持的 providerType，允许: openai-compatible / anthropic / mock");
        }
        return type;
    }

    private static void validateStatus(String status) {
        if (!"active".equals(status) && !"inactive".equals(status)) {
            throw new ServiceException(400, "status 仅支持 active / inactive");
        }
    }

    private static String requiredStr(Map<String, Object> body, String key) {
        String v = str(body.get(key));
        if (v == null || v.isBlank()) {
            throw new ServiceException(400, "缺少 " + key);
        }
        return v.trim();
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o).trim();
    }

    private static String nullableStr(Object o) {
        String v = str(o);
        return (v == null || v.isBlank()) ? null : v;
    }

    private static String strOrDefault(Object o, String def) {
        String v = str(o);
        return (v == null || v.isBlank()) ? def : v;
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a;
        }
        if (b != null && !b.isBlank()) {
            return b;
        }
        return null;
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}

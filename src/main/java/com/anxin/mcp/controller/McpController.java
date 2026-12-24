package com.anxin.mcp.controller;

import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.mcp.domain.vo.McpServerVO;
import com.anxin.mcp.domain.vo.McpToolDef;
import com.anxin.mcp.service.IMcpService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 管理 HTTP 接口。
 * <p>
 * 统一返回 {@link AjaxResult}；连接为按需短连，不常驻。
 */
@RestController
public class McpController extends BaseController {

	private final IMcpService mcpService;

	public McpController(IMcpService mcpService) {
		this.mcpService = mcpService;
	}

	/**
	 * 服务器列表（内置 + 当前用户），含按需探测的 connected / toolCount。
	 */
	@GetMapping("/api/mcp/servers")
	public AjaxResult servers() {
		List<McpServerVO> list = mcpService.listServers();
		return success(list);
	}

	/**
	 * 新增 MCP 配置。
	 */
	@PostMapping("/api/mcp/add")
	public AjaxResult add(@RequestBody Map<String, Object> body) {
		boolean connected = mcpService.addServer(body);
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("connected", connected);
		data.put("server", body != null ? body.get("name") : null);
		return success(data);
	}

	/**
	 * 更新用户自建 MCP。
	 */
	@PostMapping("/api/mcp/update")
	public AjaxResult update(@RequestBody Map<String, Object> body) {
		mcpService.updateServer(body);
		return success();
	}

	/**
	 * 删除用户自建 MCP。
	 */
	@PostMapping("/api/mcp/remove")
	public AjaxResult remove(@RequestBody Map<String, Object> body) {
		String serverName = body == null || body.get("server_name") == null
				? null : String.valueOf(body.get("server_name"));
		mcpService.removeServer(serverName);
		return success();
	}

	/**
	 * 主动测试 MCP（initialize + tools/list），返回详细报告。停用也可测。
	 */
	@PostMapping("/api/mcp/test")
	public AjaxResult test(@RequestBody Map<String, Object> body) {
		if (body == null) {
			throw new ServiceException(400, "缺少请求体");
		}
		String serverName = body.get("server_name") == null ? null : String.valueOf(body.get("server_name"));
		Map<String, Object> report = mcpService.testServer(serverName);
		return success(report);
	}

	/**
	 * 探测连接 / 断开占位（兼容旧前端；新 UI 请用 /api/mcp/test）。
	 */
	@PostMapping("/api/mcp/connect")
	public AjaxResult connect(@RequestBody Map<String, Object> body) {
		if (body == null) {
			throw new ServiceException(400, "缺少请求体");
		}
		String serverName = body.get("server_name") == null ? null : String.valueOf(body.get("server_name"));
		String action = body.get("action") == null ? null : String.valueOf(body.get("action"));
		Map<String, Object> data = mcpService.connect(serverName, action);
		return success(data);
	}

	/**
	 * 批量导入 {@code {mcpServers:{...}}}。
	 */
	@PostMapping("/api/mcp/import")
	public AjaxResult importServers(@RequestBody Map<String, Object> body) {
		int imported = mcpService.importServers(body);
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("imported", imported);
		return success(data);
	}

	/**
	 * 所有可见且启用的 MCP 工具定义（按需短连聚合）。
	 */
	@GetMapping("/api/mcp/tools")
	public AjaxResult tools() {
		List<McpToolDef> tools = mcpService.listTools();
		return success(tools);
	}

	/**
	 * resources/list。可选 query {@code server_name} 收窄。
	 */
	@GetMapping("/api/mcp/resources")
	public AjaxResult resources(@org.springframework.web.bind.annotation.RequestParam(value = "server_name", required = false) String serverName) {
		return success(mcpService.listResources(serverName));
	}

	/**
	 * resources/read。body：server_name、uri。
	 */
	@PostMapping("/api/mcp/resources/read")
	public AjaxResult readResource(@RequestBody Map<String, Object> body) {
		if (body == null) {
			throw new ServiceException(400, "缺少请求体");
		}
		String serverName = body.get("server_name") == null ? null : String.valueOf(body.get("server_name"));
		String uri = body.get("uri") == null ? null : String.valueOf(body.get("uri"));
		String text = mcpService.readResource(serverName, uri);
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("server_name", serverName);
		data.put("uri", uri);
		data.put("text", text != null ? text : "");
		return success(data);
	}

	/**
	 * prompts/list。可选 {@code server_name}。
	 */
	@GetMapping("/api/mcp/prompts")
	public AjaxResult prompts(@org.springframework.web.bind.annotation.RequestParam(value = "server_name", required = false) String serverName) {
		return success(mcpService.listPrompts(serverName));
	}

	/**
	 * prompts/get。body：server_name、prompt_name、arguments?。
	 */
	@PostMapping("/api/mcp/prompts/get")
	@SuppressWarnings("unchecked")
	public AjaxResult getPrompt(@RequestBody Map<String, Object> body) {
		if (body == null) {
			throw new ServiceException(400, "缺少请求体");
		}
		String serverName = body.get("server_name") == null ? null : String.valueOf(body.get("server_name"));
		String promptName = firstNonBlank(
				body.get("prompt_name") == null ? null : String.valueOf(body.get("prompt_name")),
				body.get("name") == null ? null : String.valueOf(body.get("name")));
		Map<String, Object> arguments = Map.of();
		Object argsObj = body.get("arguments");
		if (argsObj instanceof Map<?, ?> m) {
			arguments = (Map<String, Object>) m;
		}
		String text = mcpService.getPrompt(serverName, promptName, arguments);
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("server_name", serverName);
		data.put("prompt_name", promptName);
		data.put("text", text != null ? text : "");
		return success(data);
	}

	/**
	 * Elicitation 用户回复（与 ask_user 的 /api/answer 分工）。
	 * body：elicitId、action=accept|decline|cancel、content?。
	 */
	@PostMapping("/api/mcp/elicit/answer")
	@SuppressWarnings("unchecked")
	public AjaxResult elicitAnswer(@RequestBody Map<String, Object> body) {
		if (body == null) {
			throw new ServiceException(400, "缺少请求体");
		}
		String elicitId = body.get("elicitId") == null ? null : String.valueOf(body.get("elicitId"));
		String action = body.get("action") == null ? "cancel" : String.valueOf(body.get("action"));
		Map<String, Object> content = Map.of();
		Object c = body.get("content");
		if (c instanceof Map<?, ?> m) {
			content = (Map<String, Object>) m;
		}
		boolean ok = mcpService.resumeElicitation(elicitId, action, content);
		if (!ok) {
			throw new ServiceException(400, "elicitId 无效或已失效");
		}
		return success();
	}

	/**
	 * Sampling 用户确认（request / response 两阶段）。
	 * body：samplingId、action=accept|decline|cancel、content?（systemPrompt/userText/model/responseText）。
	 */
	@PostMapping("/api/mcp/sampling/answer")
	@SuppressWarnings("unchecked")
	public AjaxResult samplingAnswer(@RequestBody Map<String, Object> body) {
		if (body == null) {
			throw new ServiceException(400, "缺少请求体");
		}
		String samplingId = body.get("samplingId") == null ? null : String.valueOf(body.get("samplingId"));
		String action = body.get("action") == null ? "cancel" : String.valueOf(body.get("action"));
		Map<String, Object> content = Map.of();
		Object c = body.get("content");
		if (c instanceof Map<?, ?> m) {
			content = (Map<String, Object>) m;
		}
		boolean ok = mcpService.resumeSampling(samplingId, action, content);
		if (!ok) {
			throw new ServiceException(400, "samplingId 无效或已失效");
		}
		return success();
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
}

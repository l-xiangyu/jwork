package com.anxin.project.controller;

import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.entity.TableDataInfo;
import com.anxin.framework.web.exception.ServiceException;
import com.anxin.project.domain.vo.ChatProjectVO;
import com.anxin.project.service.IChatProjectService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 聊天项目 HTTP 接口。
 * <p>
 * 路径参数 {@code id} 为业务 {@code project_id}。
 */
@RestController
public class ChatProjectController extends BaseController {

    private final IChatProjectService chatProjectService;

    public ChatProjectController(IChatProjectService chatProjectService) {
        this.chatProjectService = chatProjectService;
    }

    /**
     * 项目列表（对话历史数据源）。
     * <p>
     * 兼容两种调用：
     * <ul>
     *   <li>不传 {@code pageNum}/{@code pageSize}：返回全量 {@link AjaxResult}（Bootstrap / agent 同步等旧调用）</li>
     *   <li>传入分页参数：{@link BaseController#startPage()} + {@link TableDataInfo}（侧栏历史无限滚动）</li>
     * </ul>
     * {@code name} 按项目标题模糊匹配（LIKE），不搜消息正文。
     *
     * @param name    标题关键字，可空
     * @param request 用于判断是否携带分页参数
     * @return 全量时为 {@link AjaxResult}；分页时为 {@link TableDataInfo}
     */
    @GetMapping("/api/projects")
    public Object list(@RequestParam(value = "name", required = false) String name,
                       HttpServletRequest request) {
        // 有 pageNum/pageSize（或兼容 page）才启用 PageHelper，否则保持原全量行为
        if (hasPageParams(request)) {
            startPage();
            List<ChatProjectVO> list = chatProjectService.listProjects(name);
            // rows + total，供前端判断 hasMore
            return getDataTable(list);
        }
        return success(chatProjectService.listProjects(name));
    }

    /**
     * 创建项目。
     */
    @PostMapping("/api/projects")
    public AjaxResult create(@RequestBody(required = false) Map<String, Object> body) {
        String name = body == null ? null : asString(body.get("name"));
        ChatProjectVO vo = chatProjectService.createProject(name);
        return success(vo);
    }

    /**
     * 重命名项目。
     */
    @PutMapping("/api/projects/{id}")
    public AjaxResult rename(@PathVariable("id") String id,
                             @RequestBody Map<String, Object> body) {
        if (body == null || body.get("name") == null) {
            throw new ServiceException(400, "name 不能为空");
        }
        ChatProjectVO vo = chatProjectService.renameProject(id, asString(body.get("name")));
        return success(vo);
    }

    /**
     * 删除项目。
     */
    @DeleteMapping("/api/projects/{id}")
    public AjaxResult delete(@PathVariable("id") String id) {
        chatProjectService.deleteProject(id);
        return success();
    }

    /**
     * 智能重命名。
     */
    @PostMapping("/api/projects/{id}/auto-rename")
    public AjaxResult autoRename(@PathVariable("id") String id,
                                 @RequestBody Map<String, Object> body) {
        if (body == null) {
            throw new ServiceException(400, "缺少请求体");
        }
        String question = asString(body.get("question"));
        Map<String, String> data = chatProjectService.autoRename(id, question);
        return success(data);
    }

    /**
     * 项目文件最后修改时间。
     */
    @GetMapping("/api/projects/{id}/last-file-updated-time")
    public AjaxResult lastFileUpdatedTime(@PathVariable("id") String id) {
        Date time = chatProjectService.lastFileUpdatedTime(id);
        Map<String, Object> data = new LinkedHashMap<>();
        if (time == null) {
            data.put("time", null);
        } else {
            data.put("time", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(time));
        }
        return success(data);
    }

    /**
     * 将任意值转为字符串；null 保持 null。
     *
     * @param value 原始值
     * @return 字符串或 null
     */
    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 判断请求是否携带分页参数。
     * <p>
     * 任一非空即视为分页请求：优先识别 {@code pageNum}，兼容计划文档中的 {@code page}，以及单独传 {@code pageSize}。
     *
     * @param request 当前 HTTP 请求
     * @return true 表示应走 PageHelper 分页
     */
    private static boolean hasPageParams(HttpServletRequest request) {
        String pageNum = request.getParameter("pageNum");
        if (pageNum != null && !pageNum.isBlank()) {
            return true;
        }
        // 兼容 page 别名（与 BaseController.startPage 一致）
        String page = request.getParameter("page");
        if (page != null && !page.isBlank()) {
            return true;
        }
        String pageSize = request.getParameter("pageSize");
        return pageSize != null && !pageSize.isBlank();
    }
}

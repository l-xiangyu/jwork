package com.anxin.recycle.controller;

import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.recycle.domain.vo.RecycleItemVO;
import com.anxin.recycle.service.IRecycleService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 回收站 HTTP：list / restore / delete（单条永久）/ empty。
 */
@RestController
public class RecycleController extends BaseController {

    private final IRecycleService recycleService;

    public RecycleController(IRecycleService recycleService) {
        this.recycleService = recycleService;
    }

    /**
     * 回收站列表。
     */
    @GetMapping("/api/recycle/list")
    public AjaxResult list() {
        List<RecycleItemVO> items = recycleService.list();
        return success(items);
    }

    /**
     * 恢复。body：{@code id}（优先）、{@code type}（project|file）、{@code name}（兼容）。
     */
    @PostMapping("/api/recycle/restore")
    public AjaxResult restore(@RequestBody(required = false) Map<String, Object> body) {
        recycleService.restore(asString(body, "id"), asString(body, "type"), asString(body, "name"));
        return success();
    }

    /**
     * 单条永久删除。body：{@code id}、{@code type}、{@code name}（兼容）。
     */
    @PostMapping("/api/recycle/delete")
    public AjaxResult delete(@RequestBody(required = false) Map<String, Object> body) {
        recycleService.deletePermanent(asString(body, "id"), asString(body, "type"), asString(body, "name"));
        return success();
    }

    /**
     * 清空回收站。
     */
    @PostMapping("/api/recycle/empty")
    public AjaxResult empty() {
        recycleService.empty();
        return success();
    }

    private static String asString(Map<String, Object> body, String key) {
        if (body == null || body.get(key) == null) {
            return null;
        }
        return String.valueOf(body.get(key));
    }
}

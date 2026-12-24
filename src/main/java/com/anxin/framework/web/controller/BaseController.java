package com.anxin.framework.web.controller;

import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.entity.TableDataInfo;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

/**
 * 控制器基类（若依风格），提供分页与统一返回辅助方法。
 */
public abstract class BaseController {

    /** 默认页码 */
    private static final int DEFAULT_PAGE_NUM = 1;

    /** 默认每页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /**
     * 从请求参数读取 pageNum/pageSize 并启动 PageHelper 分页。
     * 兼容计划文档中的 {@code page} 参数名（优先 pageNum，其次 page）。
     */
    protected void startPage() {
        HttpServletRequest request = currentRequest();
        int pageNum = parseIntParam(request, "pageNum", -1);
        if (pageNum < 1) {
            pageNum = parseIntParam(request, "page", DEFAULT_PAGE_NUM);
        }
        int pageSize = parseIntParam(request, "pageSize", DEFAULT_PAGE_SIZE);
        PageHelper.startPage(pageNum, pageSize);
    }

    /**
     * 封装分页查询结果。
     */
    protected TableDataInfo getDataTable(List<?> list) {
        PageInfo<?> pageInfo = new PageInfo<>(list);
        return TableDataInfo.success(list, pageInfo.getTotal());
    }

    protected AjaxResult success() {
        return AjaxResult.success();
    }

    protected AjaxResult success(Object data) {
        return AjaxResult.success(data);
    }

    protected AjaxResult success(String msg, Object data) {
        return AjaxResult.success(msg, data);
    }

    protected AjaxResult error(String msg) {
        return AjaxResult.error(msg);
    }

    protected AjaxResult error(int code, String msg) {
        return AjaxResult.error(code, msg);
    }

    private static HttpServletRequest currentRequest() {
        ServletRequestAttributes attributes =
            (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new IllegalStateException("当前线程无 HTTP 请求上下文");
        }
        return attributes.getRequest();
    }

    private static int parseIntParam(HttpServletRequest request, String name, int defaultValue) {
        String value = request.getParameter(name);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}

package com.anxin.auth.controller;

import com.anxin.auth.domain.SysUser;
import com.anxin.auth.service.UserAdminService;
import com.anxin.framework.web.controller.BaseController;
import com.anxin.framework.web.entity.AjaxResult;
import com.anxin.framework.web.entity.TableDataInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 用户管理 API。
 * <p>
 * 路径统一 {@code /api/users}（不按角色拆双接口）。当前：已登录即可调用；细粒度权限后续再加。
 * 系统管理（模型/审计）仍在 {@code /api/admin/**}，仅超管。
 */
@RestController
@RequestMapping("/api/users")
public class UserAdminController extends BaseController {

    private final UserAdminService userAdminService;

    /** @param userAdminService 用户管理服务 */
    public UserAdminController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    /** 分页列表。Query：pageNum / pageSize（或 page）。返回 {@link SysUser} 行。 */
    @GetMapping
    public TableDataInfo list() {
        startPage();
        List<SysUser> list = userAdminService.listUsers();
        return getDataTable(list);
    }

    /** 开户。Body：userName, password, nickName, email（邮箱必填） */
    @PostMapping
    public AjaxResult create(@RequestBody Map<String, String> body) {
        return success(userAdminService.createUser(
                bodyField(body, "userName", "username"),
                body != null ? body.get("password") : null,
                body != null ? body.get("nickName") : null,
                body != null ? body.get("email") : null));
    }

    /** 禁用用户（会踢光其全部会话） */
    @PostMapping("/{id}/disable")
    public AjaxResult disable(@PathVariable("id") String id) {
        userAdminService.setStatus(id, false);
        return success("已禁用");
    }

    /** 启用用户（会踢光其全部会话） */
    @PostMapping("/{id}/enable")
    public AjaxResult enable(@PathVariable("id") String id) {
        userAdminService.setStatus(id, true);
        return success("已启用");
    }

    /** 重置密码。Body：password */
    @PostMapping("/{id}/reset-password")
    public AjaxResult resetPassword(@PathVariable("id") String id,
                                    @RequestBody Map<String, String> body,
                                    HttpServletRequest request) {
        userAdminService.resetPassword(id, body != null ? body.get("password") : null, request);
        return success("密码已重置");
    }

    /** 解除登录限制（账号失败/锁定 + 相关 IP 限流） */
    @PostMapping("/{id}/unlock-login")
    public AjaxResult unlockLogin(@PathVariable("id") String id, HttpServletRequest request) {
        userAdminService.unlockLogin(id, request);
        return success("已解除登录锁定与相关 IP 限流");
    }

    /** 软删除用户 */
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") String id) {
        userAdminService.deleteUser(id);
        return success("已删除");
    }

    /** 优先读 primary，兼容旧字段名 fallback */
    private static String bodyField(Map<String, String> body, String primary, String fallback) {
        if (body == null) {
            return null;
        }
        String v = body.get(primary);
        if (v != null && !v.isBlank()) {
            return v;
        }
        return body.get(fallback);
    }
}

package com.anxin.auth.security;

import com.anxin.auth.mapper.SysUserMapper;
import com.anxin.auth.session.SessionService;
import com.anxin.config.Config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.XXssProtectionHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Spring Security 访问规则（自上而下匹配，先命中先生效）。
 * <ul>
 *   <li>{@code permitAll()}：匿名也可访问（不要求登录）</li>
 *   <li>{@code authenticated()}：必须已登录（有有效会话 / SecurityContext）</li>
 *   <li>{@code hasRole("ADMIN")}：已登录且具备 {@code ROLE_ADMIN}（本项目超管 id=1 登录时写入）</li>
 *   <li>{@code anyRequest()}：上面都没匹配到的其余请求</li>
 * </ul>
 * CSRF：Cookie + SameSite=Lax 为主对策（见 AuthCookieSupport）；API 无表单登录态 CSRF Token。
 * CORS：显式 Origin 白名单（见 {@link #corsConfigurationSource()}）。
 * <p>
 * SSE：{@code requireExplicitSave(false)} + 会话 Filter 参与 ASYNC，避免收尾派发变匿名导致连接挂起。
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * BCrypt 密码编码器（注册 / 登录 / 改密统一使用）。
     *
     * @return PasswordEncoder
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Cookie 会话认证过滤器（挂到 UsernamePasswordAuthenticationFilter 之前）。
     *
     * @param sessionService 会话服务
     * @param sysUserMapper  用户查询（复核停用/软删）
     * @return 过滤器实例
     */
    @Bean
    public SessionAuthenticationFilter sessionAuthenticationFilter(SessionService sessionService,
                                                                   SysUserMapper sysUserMapper) {
        return new SessionAuthenticationFilter(sessionService, sysUserMapper);
    }

    /**
     * CORS：仅当 {@link Config#corsAllowedOrigins()} 非空时启用；禁止 {@code *} + credentials。
     *
     * @return CORS 配置源
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        List<String> origins = Config.corsAllowedOrigins();
        if (origins.isEmpty()) {
            // 未配置白名单则不注册任何 Origin（同源即可）
            return source;
        }
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        // 允许携带 Cookie 会话
        config.setAllowCredentials(true);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setMaxAge(3600L);
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /**
     * 安全过滤链：无状态会话 + Cookie 鉴权 + 路径级授权。
     *
     * @param http                        HttpSecurity
     * @param sessionAuthenticationFilter 会话过滤器
     * @return SecurityFilterChain
     * @throws Exception 配置异常
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   SessionAuthenticationFilter sessionAuthenticationFilter)
            throws Exception {
        http
                // Cookie 会话 + SameSite，关闭表单 CSRF Token
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                // SSE/SseEmitter 结束时会 ASYNC 再入 Security 链；须自动保存/恢复上下文，否则变匿名 → Access Denied，连接挂死
                .securityContext(sc -> sc.requireExplicitSave(false))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .frameOptions(frame -> frame.sameOrigin())
                        .contentTypeOptions(Customizer.withDefaults())
                        .xssProtection(xss -> xss.headerValue(XXssProtectionHeaderWriter.HeaderValue.ENABLED_MODE_BLOCK))
                        .referrerPolicy(referrer -> referrer.policy(
                                ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
                .authorizeHttpRequests(auth -> auth
                        // —— 以下 permitAll：未登录也可访问 ——
                        // 登录换会话 Cookie
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        // 登出清会话（未带 Cookie 时也允许，避免前端卡死）
                        .requestMatchers(HttpMethod.POST, "/api/auth/logout").permitAll()
                        // 鉴权链路探活（部署/排障）
                        .requestMatchers(HttpMethod.GET, "/api/auth/health").permitAll()
                        // 登录/注册用图形验证码
                        .requestMatchers(HttpMethod.GET, "/api/auth/captcha").permitAll()
                        // 注册：发邮箱验证码
                        .requestMatchers(HttpMethod.POST, "/api/auth/register/send-code").permitAll()
                        // 注册：提交开户
                        .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                        // 前端是否展示「注册」入口
                        .requestMatchers(HttpMethod.GET, "/api/auth/register-enabled").permitAll()
                        // 忘记密码：发邮箱 OTP（须图形验证码）
                        .requestMatchers(HttpMethod.POST, "/api/auth/forgot-password/send-code").permitAll()
                        // 忘记密码：用 OTP 重置密码
                        .requestMatchers(HttpMethod.POST, "/api/auth/forgot-password/reset").permitAll()
                        // MCP OAuth：AS 回跳 + CIMD 元数据（须匿名可读）
                        .requestMatchers(HttpMethod.GET, "/api/mcp/oauth/callback").permitAll()
                        .requestMatchers(HttpMethod.GET, "/oauth/mcp-client-metadata.json").permitAll()
                        // 前端静态资源（SPA 入口与打包资源），否则未登录打不开登录页
                        .requestMatchers("/", "/index.html", "/favicon.ico",
                                "/css/**", "/js/**", "/img/**", "/fonts/**",
                                "/frontend/**", "/static/**").permitAll()

                        // —— 以下 authenticated：任意已登录用户 ——
                        // 须写在 /api/admin/** 之前：路径更具体，否则会被下面通配抢走
                        // 用户自助：创建/列表/改删自己的自定义员工（非超管专属）
                        .requestMatchers("/api/admin/employees/**").authenticated()

                        // —— 系统管理路径：当前为登录即可（细粒度角色后续再收紧）——
                        // 其余 /api/admin/**（如 /api/admin/agents 内置员工管理、模型/审计等）
                        .requestMatchers("/api/admin/**").authenticated()

                        // —— 写操作：当前放宽为登录即可（细粒度权限后续再收紧）——
                        // MCP 增删改/导入
                        .requestMatchers(HttpMethod.POST, "/api/mcp/add", "/api/mcp/update", "/api/mcp/remove", "/api/mcp/import").authenticated()
                        // 系统技能热加载
                        .requestMatchers(HttpMethod.POST, "/api/skills/reload").authenticated()

                        // —— 兜底：上面都未匹配的请求 ——
                        // 含 /api/marketplace、/api/employees/hired、/api/users/**、聊天/工作区等；须登录
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            // 未认证统一 JSON 401
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write("{\"code\":401,\"msg\":\"未登录或会话已失效\",\"data\":null}");
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            // 已认证但权限不足统一 JSON 403
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write("{\"code\":403,\"msg\":\"无权限\",\"data\":null}");
                        }))
                .addFilterBefore(sessionAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}

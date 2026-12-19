package com.company.ems.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 当前操作人：身份只从服务端安全上下文取，禁止由请求参数传入（防伪造审批人/创建人）。
 *
 * 接入 JWT 后：过滤器解析 token 把 userId 写入 Authentication 的 name/details，
 * 本类解析逻辑在 resolve() 中扩展即可，Controller 无需改动。
 * 本期 P0 骨架未启用认证（EmsApplication 排除了 SecurityAutoConfiguration），
 * 此时返回 null —— 审计字段 created_by 允许为 null，不影响功能，但不再信任客户端传值。
 */
@Component
public class CurrentOperator {

    public Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return null;
        Object principal = auth.getPrincipal();
        if (principal == null || "anonymousUser".equals(principal)) return null;
        return resolve(auth, principal);
    }

    private Long resolve(Authentication auth, Object principal) {
        // JWT 接入点：把 userId 放入 Authentication.getName() 或 details
        try {
            String name = auth.getName();
            if (name != null && name.matches("\\d+")) return Long.valueOf(name);
        } catch (NumberFormatException ignored) {
            // 非数字身份（如用户名），交由后续 JWT 方案补充映射
        }
        return null;
    }
}

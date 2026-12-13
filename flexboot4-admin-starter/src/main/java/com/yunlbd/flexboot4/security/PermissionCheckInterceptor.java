package com.yunlbd.flexboot4.security;

import com.yunlbd.flexboot4.common.ApiResult;
import com.yunlbd.flexboot4.common.annotation.RequirePermission;
import com.yunlbd.flexboot4.config.IgnoreUrlsConfig;
import com.yunlbd.flexboot4.controller.sys.BaseCrudController;
import com.yunlbd.flexboot4.metrics.MetricsRecorder;
import com.yunlbd.flexboot4.util.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * Permission interceptor.
 * <p>
 * Rule:
 * 1. If URI matches effective ignore URLs, allow.
 * 2. If method has {@code @RequirePermission}, obey it.
 * 3. If method is inherited from {@code BaseCrudController}, auto-resolve permission code
 *    using {@link BaseCrudController#permissionPrefix()} or entity simple name.
 * 4. For any URI under configured default-deny prefixes (default {@code /api/admin/}),
 *    methods without annotation are denied by default.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PermissionCheckInterceptor implements HandlerInterceptor {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final IgnoreUrlsConfig ignoreUrlsConfig;
    private final MetricsRecorder metricsRecorder;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        String uri = request.getRequestURI();
        for (String pattern : ignoreUrlsConfig.getEffectiveUrls()) {
            if (pathMatcher.match(pattern, uri)) {
                return true;
            }
        }

        LoginUser loginUser = SecurityUtils.getLoginUser();
        if (loginUser == null) {
            metricsRecorder.increment("flexboot4.auth.anonymous_denied", Map.of("uri", uri));
            return writeError(response, HttpStatus.UNAUTHORIZED, "未认证或令牌无效/过期", "anonymous_denied");
        }

        if (loginUser.isSuperAdmin()) {
            return true;
        }

        RequirePermission annotation = handlerMethod.getMethodAnnotation(RequirePermission.class);
        if (annotation != null) {
            if (annotation.skip()) {
                return true;
            }
            if (!annotation.value().isEmpty()) {
                return checkPermission(loginUser, annotation.value(), request, response);
            }
        }

        Object controller = handlerMethod.getBean();
        if (controller instanceof BaseCrudController<?, ?, ?, ?, ?, ?, ?> baseCrudController) {
            String requiredPermission = buildPermissionFromRequest(handlerMethod, baseCrudController);
            if (requiredPermission != null) {
                return checkPermission(loginUser, requiredPermission, request, response);
            }
        }

        if (isDefaultDenyUri(uri)) {
            metricsRecorder.increment("flexboot4.permission.denied", Map.of(
                    "uri", uri,
                    "reason", "missing_annotation"
            ));
            return writeError(response, HttpStatus.FORBIDDEN, "权限不足，禁止访问", "missing_annotation");
        }

        return true;
    }

    private boolean isDefaultDenyUri(String uri) {
        if (uri == null) {
            return false;
        }
        for (String prefix : ignoreUrlsConfig.getEffectiveDefaultDenyPrefixes()) {
            if (uri.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private boolean checkPermission(LoginUser loginUser,
                                    String requiredPermission,
                                    HttpServletRequest request,
                                    HttpServletResponse response) {
        if (!loginUser.hasPermission(requiredPermission)) {
            log.warn("Permission denied: user={}, permission={}, uri={}",
                    loginUser.getSysUser().getUsername(),
                    requiredPermission,
                    request.getRequestURI());
            metricsRecorder.increment("flexboot4.permission.denied", Map.of(
                    "uri", request.getRequestURI(),
                    "permission", requiredPermission,
                    "reason", "missing_permission"
            ));
            return writeError(response, HttpStatus.FORBIDDEN, "权限不足，禁止访问", "missing_permission");
        }
        return true;
    }

    private boolean writeError(HttpServletResponse response, HttpStatus status, String message, String reason) {
        response.setStatus(status.value());
        response.setContentType("application/json;charset=UTF-8");
        try {
            ApiResult<String> body = ApiResult.error(status.value(), message);
            response.getWriter().write(OBJECT_MAPPER.writeValueAsString(body));
        } catch (Exception e) {
            log.error("Failed to write {} response, reason={}", status.value(), reason, e);
        }
        return false;
    }

    /**
     * Build permission from BaseCrudController method name.
     * Format: {prefix}:{operation}
     */
    private String buildPermissionFromRequest(HandlerMethod handlerMethod, BaseCrudController<?, ?, ?, ?, ?, ?, ?> controller) {
        String method = handlerMethod.getMethod().getName();
        String prefix = resolvePermissionPrefix(controller);

        return switch (method) {
            case "create" -> prefix + ":add";
            case "update" -> prefix + ":edit";
            case "remove", "removeBatch" -> prefix + ":delete";
            case "get", "page", "list" -> prefix + ":list";
            case "exportGet", "exportPost" -> prefix + ":export";
            case "importExcel" -> prefix + ":import";
            default -> null;
        };
    }

    private String resolvePermissionPrefix(BaseCrudController<?, ?, ?, ?, ?, ?, ?> controller) {
        String customPrefix = controller.permissionPrefix();
        if (customPrefix != null && !customPrefix.isBlank()) {
            String normalized = customPrefix.trim();
            while (normalized.endsWith(":")) {
                normalized = normalized.substring(0, normalized.length() - 1);
            }
            if (!normalized.isBlank()) {
                return normalized;
            }
        }
        Class<?> entityClass = controller.getEntityClass();
        if (entityClass == null) {
            return "unknown";
        }
        return toColonCase(entityClass.getSimpleName());
    }

    private String toColonCase(String name) {
        if (name == null || name.isEmpty()) {
            return name;
        }
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) {
                    result.append(':');
                }
                result.append(Character.toLowerCase(c));
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }
}

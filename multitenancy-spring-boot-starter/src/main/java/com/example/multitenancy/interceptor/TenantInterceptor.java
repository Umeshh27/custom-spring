package com.example.multitenancy.interceptor;

import com.example.multitenancy.TenantContext;
import com.example.multitenancy.resolver.TenantResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Interceptor that extracts the tenant ID from incoming HTTP requests,
 * validates the tenant, sets the TenantContext, and clears it on request completion.
 */
public class TenantInterceptor implements HandlerInterceptor {

    private final TenantResolver tenantResolver;
    private final Set<String> configuredTenantIds;

    public TenantInterceptor(TenantResolver tenantResolver, Set<String> configuredTenantIds) {
        this.tenantResolver = tenantResolver;
        this.configuredTenantIds = configuredTenantIds;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        if (uri.startsWith("/actuator") || uri.startsWith("/error") || uri.startsWith("/favicon.ico")) {
            return true;
        }

        String tenantId = tenantResolver.resolveTenantId(request);

        if (tenantId == null || tenantId.trim().isEmpty()) {
            sendErrorResponse(response, HttpServletResponse.SC_BAD_REQUEST, "Bad Request", "X-Tenant-ID header is missing");
            return false;
        }

        tenantId = tenantId.trim();

        if (!configuredTenantIds.contains(tenantId)) {
            sendErrorResponse(response, HttpServletResponse.SC_NOT_FOUND, "Not Found", "Tenant not found: " + tenantId);
            return false;
        }

        TenantContext.setCurrentTenant(tenantId);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        TenantContext.clear();
    }

    private void sendErrorResponse(HttpServletResponse response, int statusCode, String error, String message) throws IOException {
        response.setStatus(statusCode);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        String json = String.format("{\"error\":\"%s\",\"message\":\"%s\"}",
                escapeJson(error),
                escapeJson(message));
        response.getWriter().write(json);
        response.getWriter().flush();
    }

    private String escapeJson(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\b", "\\b")
                    .replace("\f", "\\f")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\t", "\\t");
    }
}

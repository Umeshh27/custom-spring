package com.example.multitenancy.resolver;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Strategy interface for resolving tenant identity from an incoming HTTP request.
 */
public interface TenantResolver {

    /**
     * Resolves the tenant ID from the given HTTP request.
     *
     * @param request the current HTTP servlet request
     * @return the resolved tenant ID, or null if not found
     */
    String resolveTenantId(HttpServletRequest request);
}

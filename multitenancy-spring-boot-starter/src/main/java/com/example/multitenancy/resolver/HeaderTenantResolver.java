package com.example.multitenancy.resolver;

import jakarta.servlet.http.HttpServletRequest;

/**
 * TenantResolver implementation that resolves the tenant ID from an HTTP header.
 */
public class HeaderTenantResolver implements TenantResolver {

    public static final String DEFAULT_HEADER_NAME = "X-Tenant-ID";
    private final String headerName;

    public HeaderTenantResolver() {
        this(DEFAULT_HEADER_NAME);
    }

    public HeaderTenantResolver(String headerName) {
        this.headerName = (headerName != null && !headerName.trim().isEmpty())
                ? headerName
                : DEFAULT_HEADER_NAME;
    }

    @Override
    public String resolveTenantId(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        return request.getHeader(this.headerName);
    }

    public String getHeaderName() {
        return headerName;
    }
}

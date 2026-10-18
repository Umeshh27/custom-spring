package com.example.multitenancy.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Configuration properties for multi-tenancy auto-configuration.
 */
@ConfigurationProperties(prefix = "multitenancy")
public class MultiTenancyProperties {

    /**
     * Whether multi-tenancy auto-configuration is enabled.
     */
    private boolean enabled = true;

    /**
     * HTTP Header name used to resolve tenant ID (defaults to X-Tenant-ID).
     */
    private String headerName = "X-Tenant-ID";

    /**
     * List of tenant database configurations.
     */
    private List<TenantProperties> tenants = new ArrayList<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getHeaderName() {
        return headerName;
    }

    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }

    public List<TenantProperties> getTenants() {
        return tenants;
    }

    public void setTenants(List<TenantProperties> tenants) {
        this.tenants = tenants;
    }

    public Set<String> getTenantIds() {
        return tenants.stream()
                .map(TenantProperties::getId)
                .collect(Collectors.toSet());
    }
}

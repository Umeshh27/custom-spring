package com.example.multitenancy.datasource;

import com.example.multitenancy.TenantContext;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

/**
 * Dynamic routing DataSource implementation that switches between tenant data sources
 * at runtime based on the tenant ID stored in TenantContext.
 */
public class TenantAwareRoutingDataSource extends AbstractRoutingDataSource {

    @Override
    protected Object determineCurrentLookupKey() {
        return TenantContext.getCurrentTenant();
    }
}

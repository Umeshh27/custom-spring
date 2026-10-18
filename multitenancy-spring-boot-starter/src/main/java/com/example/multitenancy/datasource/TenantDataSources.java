package com.example.multitenancy.datasource;

import java.util.Collections;
import java.util.Map;

/**
 * Holder wrapper for configured tenant DataSources to ensure strong typing
 * and prevent Spring bean resolution conflicts with framework Maps.
 */
public class TenantDataSources {

    private final Map<Object, Object> dataSources;

    public TenantDataSources(Map<Object, Object> dataSources) {
        this.dataSources = dataSources != null ? dataSources : Collections.emptyMap();
    }

    public Map<Object, Object> getDataSources() {
        return dataSources;
    }
}

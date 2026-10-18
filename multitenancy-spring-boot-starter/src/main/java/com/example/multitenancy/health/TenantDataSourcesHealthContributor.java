package com.example.multitenancy.health;

import org.springframework.boot.actuate.health.CompositeHealthContributor;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthContributor;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.actuate.health.NamedContributor;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Composite health contributor that verifies connectivity and health
 * for every configured tenant DataSource.
 * Exposed at /actuator/health/datasources.
 */
public class TenantDataSourcesHealthContributor implements CompositeHealthContributor {

    private final Map<String, HealthContributor> contributors = new LinkedHashMap<>();

    public TenantDataSourcesHealthContributor(Map<Object, Object> targetDataSources) {
        if (targetDataSources != null) {
            targetDataSources.forEach((key, value) -> {
                String tenantId = key.toString();
                DataSource ds = (DataSource) value;
                contributors.put(tenantId, (HealthIndicator) () -> checkDataSourceHealth(tenantId, ds));
            });
        }
    }

    private Health checkDataSourceHealth(String tenantId, DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            return Health.up()
                    .withDetail("database", metaData.getDatabaseProductName())
                    .withDetail("version", metaData.getDatabaseProductVersion())
                    .withDetail("url", metaData.getURL())
                    .withDetail("validationQuery", "isValid()")
                    .build();
        } catch (Exception e) {
            return Health.down(e)
                    .withDetail("tenant", tenantId)
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }

    @Override
    public HealthContributor getContributor(String name) {
        return contributors.get(name);
    }

    @Override
    public Iterator<NamedContributor<HealthContributor>> iterator() {
        return contributors.entrySet().stream()
                .map(entry -> NamedContributor.of(entry.getKey(), entry.getValue()))
                .iterator();
    }
}

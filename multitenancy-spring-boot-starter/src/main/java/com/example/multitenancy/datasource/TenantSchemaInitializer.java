package com.example.multitenancy.datasource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Map;

/**
 * Initializes database schemas across all tenant data sources on application startup.
 */
public class TenantSchemaInitializer implements ApplicationListener<ApplicationReadyEvent> {

    private static final Logger log = LoggerFactory.getLogger(TenantSchemaInitializer.class);

    private final Map<Object, Object> targetDataSources;
    private final ResourceLoader resourceLoader;

    public TenantSchemaInitializer(Map<Object, Object> targetDataSources, ResourceLoader resourceLoader) {
        this.targetDataSources = targetDataSources;
        this.resourceLoader = resourceLoader;
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        Resource schemaResource = resourceLoader.getResource("classpath:schema.sql");
        boolean hasSchemaResource = schemaResource.exists();

        for (Map.Entry<Object, Object> entry : targetDataSources.entrySet()) {
            String tenantId = entry.getKey().toString();
            DataSource dataSource = (DataSource) entry.getValue();
            try (Connection conn = dataSource.getConnection()) {
                if (hasSchemaResource) {
                    ResourceDatabasePopulator populator = new ResourceDatabasePopulator(schemaResource);
                    populator.setContinueOnError(true);
                    populator.populate(conn);
                    log.info("Applied schema.sql for tenant: {}", tenantId);
                } else {
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute("CREATE TABLE IF NOT EXISTS users (" +
                                "id BIGSERIAL PRIMARY KEY, " +
                                "name VARCHAR(255) NOT NULL, " +
                                "email VARCHAR(255) NOT NULL)");
                        log.info("Ensured default users table exists for tenant: {}", tenantId);
                    }
                }
            } catch (Exception e) {
                log.warn("Could not initialize schema for tenant [{}]: {}", tenantId, e.getMessage());
            }
        }
    }
}

package com.example.multitenancy.autoconfigure;

import com.example.multitenancy.config.MultiTenancyProperties;
import com.example.multitenancy.config.TenantProperties;
import com.example.multitenancy.datasource.TenantAwareRoutingDataSource;
import com.example.multitenancy.datasource.TenantDataSources;
import com.example.multitenancy.datasource.TenantSchemaInitializer;
import com.example.multitenancy.health.TenantDataSourcesHealthContributor;
import com.example.multitenancy.interceptor.TenantInterceptor;
import com.example.multitenancy.resolver.HeaderTenantResolver;
import com.example.multitenancy.resolver.TenantResolver;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.actuate.health.CompositeHealthContributor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.sql.DataSource;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Spring Boot auto-configuration for dynamic, header-based multi-tenant data source routing.
 */
@AutoConfiguration
@AutoConfigureBefore(DataSourceAutoConfiguration.class)
@ConditionalOnClass({DataSource.class, AbstractRoutingDataSource.class, HandlerInterceptor.class})
@EnableConfigurationProperties(MultiTenancyProperties.class)
@ConditionalOnProperty(prefix = "multitenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MultiTenancyAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(TenantResolver.class)
    public TenantResolver tenantResolver(MultiTenancyProperties properties) {
        return new HeaderTenantResolver(properties.getHeaderName());
    }

    @Bean
    public TenantDataSources tenantDataSources(MultiTenancyProperties properties) {
        Map<Object, Object> dataSources = new LinkedHashMap<>();

        for (TenantProperties tenant : properties.getTenants()) {
            HikariDataSource ds = new HikariDataSource();
            ds.setJdbcUrl(tenant.getUrl());
            ds.setUsername(tenant.getUsername());
            ds.setPassword(tenant.getPassword());
            if (tenant.getDriverClassName() != null && !tenant.getDriverClassName().trim().isEmpty()) {
                ds.setDriverClassName(tenant.getDriverClassName());
            }
            ds.setPoolName("TenantHikariPool-" + tenant.getId());
            dataSources.put(tenant.getId(), ds);
        }

        return new TenantDataSources(dataSources);
    }

    @Bean
    @Primary
    public DataSource dataSource(TenantDataSources tenantDataSources) {
        TenantAwareRoutingDataSource routingDataSource = new TenantAwareRoutingDataSource();
        Map<Object, Object> dataSources = tenantDataSources.getDataSources();
        routingDataSource.setTargetDataSources(dataSources);

        // Set default target data source to the first configured tenant data source
        if (!dataSources.isEmpty()) {
            DataSource defaultDs = (DataSource) dataSources.values().iterator().next();
            routingDataSource.setDefaultTargetDataSource(defaultDs);
        }

        routingDataSource.afterPropertiesSet();
        return routingDataSource;
    }

    @Bean
    @ConditionalOnMissingBean(TenantInterceptor.class)
    public TenantInterceptor tenantInterceptor(TenantResolver tenantResolver, MultiTenancyProperties properties) {
        return new TenantInterceptor(tenantResolver, properties.getTenantIds());
    }

    @Bean
    public WebMvcConfigurer tenantWebMvcConfigurer(TenantInterceptor tenantInterceptor) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(tenantInterceptor)
                        .addPathPatterns("/**")
                        .excludePathPatterns(
                                "/actuator/**",
                                "/error",
                                "/favicon.ico",
                                "/swagger-ui/**",
                                "/v3/api-docs/**"
                        );
            }
        };
    }

    @Bean("datasources")
    @ConditionalOnClass(CompositeHealthContributor.class)
    public CompositeHealthContributor datasourcesHealthContributor(TenantDataSources tenantDataSources) {
        return new TenantDataSourcesHealthContributor(tenantDataSources.getDataSources());
    }

    @Bean
    @ConditionalOnMissingBean(TenantSchemaInitializer.class)
    public TenantSchemaInitializer tenantSchemaInitializer(TenantDataSources tenantDataSources, ResourceLoader resourceLoader) {
        return new TenantSchemaInitializer(tenantDataSources.getDataSources(), resourceLoader);
    }
}

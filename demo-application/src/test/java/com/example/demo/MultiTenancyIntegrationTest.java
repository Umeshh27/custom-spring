package com.example.demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class MultiTenancyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static Long tenant1UserId;
    private static Long tenant2UserId;

    @Test
    @Order(1)
    void testAutoConfigurationImportsExistsAndValid() throws Exception {
        ClassPathResource resource = new ClassPathResource("META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports");
        assertThat(resource.exists()).isTrue();

        try (InputStream is = resource.getInputStream()) {
            String content = new String(is.readAllBytes(), StandardCharsets.UTF_8).trim();
            assertThat(content).contains("com.example.multitenancy.autoconfigure.MultiTenancyAutoConfiguration");
        }
    }

    @Test
    @Order(2)
    void testCreateUserTenant1() throws Exception {
        String payload = "{\"name\":\"Alice\",\"email\":\"alice@example.com\"}";

        MvcResult result = mockMvc.perform(post("/api/users")
                        .header("X-Tenant-ID", "tenant1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Alice")))
                .andExpect(jsonPath("$.email", is("alice@example.com")))
                .andExpect(jsonPath("$.id").exists())
                .andReturn();

        JsonNode responseNode = objectMapper.readTree(result.getResponse().getContentAsString());
        tenant1UserId = responseNode.get("id").asLong();
        assertThat(tenant1UserId).isNotNull();
    }

    @Test
    @Order(3)
    void testGetUserById_ScopedToTenant() throws Exception {
        // Querying tenant1's user under tenant1 succeeds (Requirement 7)
        mockMvc.perform(get("/api/users/" + tenant1UserId)
                        .header("X-Tenant-ID", "tenant1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(tenant1UserId.intValue())))
                .andExpect(jsonPath("$.name", is("Alice")))
                .andExpect(jsonPath("$.email", is("alice@example.com")));

        // Querying tenant1's user under tenant2 fails with 404 (Requirement 7)
        mockMvc.perform(get("/api/users/" + tenant1UserId)
                        .header("X-Tenant-ID", "tenant2"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Not Found")))
                .andExpect(jsonPath("$.message", is("User not found with id: " + tenant1UserId)));
    }

    @Test
    @Order(4)
    void testCreateUserTenant2() throws Exception {
        String payload = "{\"name\":\"Bob\",\"email\":\"bob@example.com\"}";

        MvcResult result = mockMvc.perform(post("/api/users")
                        .header("X-Tenant-ID", "tenant2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Bob")))
                .andExpect(jsonPath("$.email", is("bob@example.com")))
                .andExpect(jsonPath("$.id").exists())
                .andReturn();

        JsonNode responseNode = objectMapper.readTree(result.getResponse().getContentAsString());
        tenant2UserId = responseNode.get("id").asLong();
        assertThat(tenant2UserId).isNotNull();
    }

    @Test
    @Order(5)
    void testListUsersTenant1_ExclusivelyReturnsTenant1Users() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header("X-Tenant-ID", "tenant1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Alice")))
                .andExpect(jsonPath("$[0].email", is("alice@example.com")));
    }

    @Test
    @Order(6)
    void testListUsersTenant2_ExclusivelyReturnsTenant2Users() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header("X-Tenant-ID", "tenant2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Bob")))
                .andExpect(jsonPath("$[0].email", is("bob@example.com")));
    }

    @Test
    @Order(7)
    void testMissingTenantHeader_Returns400BadRequest() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is("X-Tenant-ID header is missing")));
    }

    @Test
    @Order(8)
    void testUnknownTenantHeader_Returns404NotFound() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header("X-Tenant-ID", "unknown_tenant"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("Not Found")))
                .andExpect(jsonPath("$.message", is("Tenant not found: unknown_tenant")));
    }

    @Test
    @Order(9)
    void testActuatorHealthDataSources_Returns200WithComponents() throws Exception {
        mockMvc.perform(get("/actuator/health/datasources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")))
                .andExpect(jsonPath("$.components.tenant1.status", is("UP")))
                .andExpect(jsonPath("$.components.tenant2.status", is("UP")))
                .andExpect(jsonPath("$.components.tenant3.status", is("UP")));
    }
}

# Multi-Tenant Spring Boot Starter & Demo Application

A reusable Spring Boot starter providing auto-configured, header-based multi-tenant data source routing using Spring's `AbstractRoutingDataSource` and `ThreadLocal` context management, accompanied by a demonstration application and automated containerization with Docker Compose.

---

## Architecture Overview

In a multi-tenant SaaS application with a database-per-tenant architecture, every incoming request belongs to an isolated tenant database. This project implements a reusable starter and an end-to-end demo application:

```
                  ┌──────────────────────┐
                  │ HTTP Request         │
                  │ X-Tenant-ID: tenant1 │
                  └──────────┬───────────┘
                             │
                             ▼
                  ┌──────────────────────┐
                  │  TenantInterceptor   │ (Validates & sets TenantContext)
                  └──────────┬───────────┘
                             │
                             ▼
             ┌───────────────────────────────┐
             │ TenantAwareRoutingDataSource  │
             │ (reads key from TenantContext)│
             └───────┬───────┬───────┬───────┘
                     │       │       │
                     ▼       ▼       ▼
                [tenant1] [tenant2] [tenant3]
```

### Components

1. **`TenantContext`**: Encapsulates a `ThreadLocal<String>` to hold the tenant ID for the lifetime of a request in a thread-safe manner. Cleared in `afterCompletion` to prevent thread-pool state leaks.
2. **`TenantResolver` & `HeaderTenantResolver`**: Extensible strategy interface for extracting tenant identifiers from HTTP requests (default: `X-Tenant-ID` header).
3. **`TenantAwareRoutingDataSource`**: Extends Spring's `AbstractRoutingDataSource`, overriding `determineCurrentLookupKey()` to retrieve the current tenant key dynamically.
4. **`TenantInterceptor`**: A Spring MVC `HandlerInterceptor` that:
   - Rejects requests missing `X-Tenant-ID` with HTTP `400 Bad Request` and `{"error":"Bad Request","message":"X-Tenant-ID header is missing"}`.
   - Rejects requests with unknown tenant IDs with HTTP `404 Not Found` and `{"error":"Not Found","message":"Tenant not found: <tenant_id>"}`.
   - Sets `TenantContext` for valid requests and unconditionally clears it after completion.
   - Bypasses health/actuator endpoints (`/actuator/**`, `/error`).
5. **`MultiTenancyAutoConfiguration`**: Auto-configures all beans based on `multitenancy.tenants` defined in `application.yml`, registered via `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.
6. **`TenantDataSourcesHealthContributor`**: Implements `CompositeHealthContributor` to expose health status for all configured tenant data sources at `GET /actuator/health/datasources`.
7. **`TenantSchemaInitializer`**: Guarantees schema creation and updates across all tenant databases on startup.

---

## Project Structure

```
custom-spring/
├── pom.xml                                           # Multi-module root POM
├── docker-compose.yml                                # Automated Docker Compose setup
├── .env.example                                      # Environment variables template
├── README.md                                         # Project documentation
├── db-init/
│   └── init-tenant-dbs.sh                            # PostgreSQL database initialization script
├── multitenancy-spring-boot-starter/                 # Reusable Spring Boot Starter Module
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/example/multitenancy/
│       │   ├── TenantContext.java                    # ThreadLocal tenant storage
│       │   ├── autoconfigure/
│       │   │   └── MultiTenancyAutoConfiguration.java# Auto-configuration entry point
│       │   ├── config/
│       │   │   ├── MultiTenancyProperties.java       # Properties with prefix 'multitenancy'
│       │   │   └── TenantProperties.java             # Individual tenant connection config
│       │   ├── datasource/
│       │   │   ├── TenantAwareRoutingDataSource.java # Dynamic routing data source
│       │   │   ├── TenantDataSources.java            # Holder wrapper for tenant DataSources
│       │   │   └── TenantSchemaInitializer.java      # Schema populator for all tenant databases
│       │   ├── health/
│       │   │   └── TenantDataSourcesHealthContributor.java # Actuator composite health indicator
│       │   ├── interceptor/
│       │   │   └── TenantInterceptor.java            # Header validation and context cleanup
│       │   └── resolver/
│       │       ├── HeaderTenantResolver.java         # Resolves tenant from HTTP header
│       │       └── TenantResolver.java               # Strategy interface for tenant resolution
│       └── resources/
│           └── META-INF/spring/
│               └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
└── demo-application/                                 # Demo Application Module
    ├── pom.xml
    ├── Dockerfile
    └── src/
        ├── main/
        │   ├── java/com/example/demo/
        │   │   ├── DemoApplication.java
        │   │   ├── controller/UserController.java    # REST API endpoints
        │   │   ├── dto/                              # Request/Response/Error DTOs
        │   │   ├── entity/User.java                  # JPA entity
        │   │   ├── exception/                        # Exceptions and GlobalExceptionHandler
        │   │   └── repository/UserRepository.java    # Spring Data JPA repository
        │   └── resources/
        │       ├── application.yml                   # Tenant database configuration
        │       └── schema.sql                        # Table schema definition
        └── test/
            ├── java/com/example/demo/
            │   └── MultiTenancyIntegrationTest.java  # Comprehensive integration tests
            └── resources/
                └── application.yml                   # Test configuration
```

---

## Getting Started

### Prerequisites

- **Java 21** or later
- **Maven 3.9+**
- **Docker & Docker Compose**

### 1. Build the Starter and Demo Locally

Run `mvn clean install` from the project root directory. This compiles the starter library, installs it into your local Maven cache (`~/.m2/repository`), compiles the demo application, and executes all unit and integration tests:

```bash
mvn clean install
```

### 2. Run with Docker Compose

Ensure Docker is running, then run from the root directory:

```bash
docker compose up --build
```

Docker Compose will:
1. Start the `postgres_db` container and execute `db-init/init-tenant-dbs.sh` to initialize `tenant1_db`, `tenant2_db`, and `tenant3_db`.
2. Wait for `postgres_db` to pass health checks (`pg_isready`).
3. Build and launch `demo_app` on port `8080`.
4. Wait for `demo_app` to become healthy via `/actuator/health`.

To stop services:
```bash
docker compose down -v
```

---

## API Endpoints & Verification

### 1. Actuator Data Sources Health Check
Checks the connectivity and status of all configured tenant data sources:
```bash
curl -X GET http://localhost:8080/actuator/health/datasources
```
**Response (200 OK):**
```json
{
  "status": "UP",
  "components": {
    "tenant1": {
      "status": "UP",
      "details": {
        "database": "PostgreSQL",
        "version": "14.x",
        "url": "jdbc:postgresql://db:5432/tenant1_db",
        "validationQuery": "isValid()"
      }
    },
    "tenant2": {
      "status": "UP",
      "details": {
        "database": "PostgreSQL",
        "version": "14.x",
        "url": "jdbc:postgresql://db:5432/tenant2_db",
        "validationQuery": "isValid()"
      }
    },
    "tenant3": {
      "status": "UP",
      "details": {
        "database": "PostgreSQL",
        "version": "14.x",
        "url": "jdbc:postgresql://db:5432/tenant3_db",
        "validationQuery": "isValid()"
      }
    }
  }
}
```

### 2. Create User in Tenant 1
```bash
curl -X POST http://localhost:8080/api/users \
  -H "X-Tenant-ID: tenant1" \
  -H "Content-Type: application/json" \
  -d '{"name": "Alice", "email": "alice@example.com"}'
```
**Response (201 Created):**
```json
{
  "id": 1,
  "name": "Alice",
  "email": "alice@example.com"
}
```

### 3. Create User in Tenant 2
```bash
curl -X POST http://localhost:8080/api/users \
  -H "X-Tenant-ID: tenant2" \
  -H "Content-Type: application/json" \
  -d '{"name": "Bob", "email": "bob@example.com"}'
```
**Response (201 Created):**
```json
{
  "id": 1,
  "name": "Bob",
  "email": "bob@example.com"
}
```

### 4. Verify Data Isolation (List Users)
- **Tenant 1 Users:**
  ```bash
  curl -X GET http://localhost:8080/api/users -H "X-Tenant-ID: tenant1"
  ```
  Returns: `[{"id": 1, "name": "Alice", "email": "alice@example.com"}]`

- **Tenant 2 Users:**
  ```bash
  curl -X GET http://localhost:8080/api/users -H "X-Tenant-ID: tenant2"
  ```
  Returns: `[{"id": 1, "name": "Bob", "email": "bob@example.com"}]`

- **Tenant 3 Users:**
  ```bash
  curl -X GET http://localhost:8080/api/users -H "X-Tenant-ID: tenant3"
  ```
  Returns: `[]`

### 5. Tenant-Scoped User Lookup by ID
- **Retrieve Tenant 1 user under Tenant 1:**
  ```bash
  curl -X GET http://localhost:8080/api/users/1 -H "X-Tenant-ID: tenant1"
  ```
  Returns: `200 OK` with `{"id": 1, "name": "Alice", "email": "alice@example.com"}`

- **Retrieve non-existent user under Tenant 3:**
  ```bash
  curl -X GET http://localhost:8080/api/users/1 -H "X-Tenant-ID: tenant3"
  ```
  Returns: `404 Not Found` with:
  ```json
  {
    "error": "Not Found",
    "message": "User not found with id: 1"
  }
  ```

### 6. Missing Header Rejection
```bash
curl -X GET http://localhost:8080/api/users
```
**Response (400 Bad Request):**
```json
{
  "error": "Bad Request",
  "message": "X-Tenant-ID header is missing"
}
```

### 7. Unknown Tenant Rejection
```bash
curl -X GET http://localhost:8080/api/users -H "X-Tenant-ID: unknown_tenant"
```
**Response (404 Not Found):**
```json
{
  "error": "Not Found",
  "message": "Tenant not found: unknown_tenant"
}
```

---

## Running the Automated Test Suite

To run all automated integration tests covering the 10 core requirements:

```bash
mvn test
```

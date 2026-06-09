# Order Processing System

A Spring Boot 3 backend for managing ecommerce orders. The service lets clients create orders, fetch order details, track status, progress orders through a controlled lifecycle, and cancel pending orders. It also exposes Swagger UI for interactive API testing and uses MySQL for persistence.

## Features

- Create an order with one or more items
- List all orders or filter orders by status
- Fetch a single order and its items by ID
- Fetch only the current status of an order
- Update order status with guarded state transitions
- Cancel only `PENDING` orders
- Automatically move `PENDING` orders to `PROCESSING` on a cron schedule
- Validate requests and return structured error responses
- Explore and test APIs through Swagger UI
- Optional Keycloak-based OAuth2 login, with Google/Microsoft/Facebook handled through Keycloak identity brokering

## Tech Stack

- Java 17
- Spring Boot 3.5.14
- Spring Web
- Spring Security
- Spring OAuth2 Client
- Spring Data JPA
- Spring Validation
- Spring Boot Actuator
- MySQL
- Springdoc OpenAPI / Swagger UI
- JUnit 5 and Mockito

## Main Dependencies

The project already includes Swagger/OpenAPI support through this dependency:

```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>2.8.16</version>
</dependency>
```

Other important dependencies in `pom.xml`:

- spring-boot-starter-web
- spring-boot-starter-data-jpa
- spring-boot-starter-validation
- spring-boot-starter-actuator
- mysql-connector-j
- spring-boot-starter-test

## Project Structure

```text
src/main/java/com/ecommerce/orderprocessing
|- config
|- controller
|- dto
|- entity
|- exception
|- repository
|- scheduler
`- service

src/main/resources
|- application.properties
`- sql/order_processing_schema.sql
```

## Running the Application

### Prerequisites

- Java 17
- Maven 3.9+ or the included Maven wrapper
- MySQL 8+

### Database Setup

By default, the app connects to a local MySQL instance using:

- Database: `order_processing_db`
- Username: `root`
- Password: `admin`
- Port: `3306`

The configured JDBC URL is:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/order_processing_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
```

Notes:

- `createDatabaseIfNotExist=true` lets MySQL create the database automatically if it does not exist.
- Table creation is handled by the SQL script at `src/main/resources/sql/order_processing_schema.sql`.
- JPA schema generation is disabled with `spring.jpa.hibernate.ddl-auto=none`.

### Application Configuration

Current runtime properties from [`application.properties`](src/main/resources/application.properties):

| Property | Value | Description |
| --- | --- | --- |
| `server.port` | `8090` | Application HTTP port |
| `spring.datasource.url` | `jdbc:mysql://localhost:3306/order_processing_db?...` | MySQL connection URL |
| `spring.datasource.username` | `root` | MySQL username |
| `spring.datasource.password` | `admin` | MySQL password |
| `spring.datasource.driver-class-name` | `com.mysql.cj.jdbc.Driver` | MySQL JDBC driver |
| `spring.jpa.hibernate.ddl-auto` | `none` | Disables Hibernate schema auto-generation |
| `spring.sql.init.mode` | `always` | Always runs SQL initialization |
| `spring.sql.init.schema-locations` | `classpath:sql/order_processing_schema.sql` | Schema bootstrap script |
| `springdoc.api-docs.path` | `/api-docs` | OpenAPI JSON endpoint |
| `springdoc.swagger-ui.path` | `/swagger-ui.html` | Swagger UI endpoint |
| `app.security.oauth2.enabled` | `false` | Keeps OAuth disabled in the default profile |
| `order.processing.pending-to-processing-cron` | `0 */5 * * * *` | Moves pending orders to processing every 5 minutes |

### Start the App

Using Maven wrapper on Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Enable OAuth with the dedicated profile:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=oauth"
```

Or package and run:

```powershell
.\mvnw.cmd clean package
java -jar target/order-processing-system-0.0.1-SNAPSHOT.jar
```

Once started, the API will be available at:

- Base URL: `http://localhost:8090`
- Swagger UI: `http://localhost:8090/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8090/api-docs`
- OAuth login trigger: `http://localhost:8090/api/v1/auth/login`
- Logged-in user details: `http://localhost:8090/api/v1/auth/me`

## Keycloak OAuth2 Setup

This project now supports OAuth2 login through Keycloak. The application integrates with Keycloak only; Google, Microsoft, Facebook, and similar providers must be added inside the Keycloak admin console as external identity providers.

### 1. Add the required dependencies

The project now includes:

- `spring-boot-starter-security`
- `spring-boot-starter-oauth2-client`
- `spring-security-test`

### 2. Create a Keycloak realm and client

Create a realm such as `order-processing`, then create a confidential or public OIDC client named `order-processing-system`.

Recommended client settings:

- Valid redirect URI: `http://localhost:8090/login/oauth2/code/keycloak`
- Valid post logout redirect URI: `http://localhost:8090/swagger-ui.html`
- Web origin: `http://localhost:8090`

### 3. Configure external login providers in Keycloak

Inside Keycloak:

- Add `Google` under Identity Providers if you want Google sign-in
- Add `Microsoft` if you want Microsoft or Azure AD sign-in
- Add `Facebook` if you want Facebook sign-in

These provider credentials stay in Keycloak. You do not add Google/Microsoft/Facebook client secrets to this Spring Boot app.

### 4. Update `application-oauth.properties`

Set:

```properties
app.security.oauth2.enabled=true
spring.security.oauth2.client.registration.keycloak.client-id=order-processing-system
spring.security.oauth2.client.registration.keycloak.client-secret=YOUR_KEYCLOAK_CLIENT_SECRET
spring.security.oauth2.client.provider.keycloak.issuer-uri=http://localhost:8080/realms/order-processing
```

If your Keycloak client is public, leave `client-secret` blank.

The OAuth client settings live in `src/main/resources/application-oauth.properties`, so the normal default profile can still start even when Keycloak is not running.

### 5. Login and logout flow

- Start login at `/api/v1/auth/login`
- Check the current session at `/api/v1/auth/me`
- Logout through `/api/v1/auth/logout`

When OAuth2 is enabled, all endpoints except Swagger, login endpoints, and health endpoints require authentication.

## Database Schema

The bootstrap SQL creates two tables:

- `orders`
- `order_items`

Highlights:

- `orders.status` is constrained to `PENDING`, `PROCESSING`, `SHIPPED`, `DELIVERED`, or `CANCELLED`
- `order_items.order_id` is a foreign key to `orders.id`
- Deleting an order cascades to its items
- Quantity must be at least `1`
- Unit price and line total must be at least `0.01`

## Order Lifecycle

Supported statuses:

- `PENDING`
- `PROCESSING`
- `SHIPPED`
- `DELIVERED`
- `CANCELLED`

Allowed status transitions:

- `PENDING -> PROCESSING`
- `PROCESSING -> SHIPPED`
- `SHIPPED -> DELIVERED`

Business rules:

- `CANCELLED` cannot be set through the generic status update endpoint
- Cancellation must go through the dedicated cancel endpoint
- Only `PENDING` orders can be cancelled
- A scheduled task moves all `PENDING` orders to `PROCESSING` every 5 minutes

## API Overview

Base path: `/api/v1/orders`

| Method | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/v1/orders` | Create a new order |
| `GET` | `/api/v1/orders` | List all orders, optionally filtered by status |
| `GET` | `/api/v1/orders/{orderId}` | Get full order details |
| `GET` | `/api/v1/orders/{orderId}/status` | Get only the current order status |
| `PATCH` | `/api/v1/orders/{orderId}/status` | Update order status with valid transitions |
| `POST` | `/api/v1/orders/{orderId}/cancel` | Cancel a pending order |

## Request and Response Models

### Create Order Request

```json
{
  "customerName": "Aarav Sharma",
  "customerEmail": "aarav.sharma@example.com",
  "shippingAddress": "221B Baker Street, Kolkata",
  "items": [
    {
      "productCode": "SKU-1001",
      "productName": "Mechanical Keyboard",
      "quantity": 2,
      "unitPrice": 2499.50
    },
    {
      "productCode": "SKU-1002",
      "productName": "Wireless Mouse",
      "quantity": 1,
      "unitPrice": 1299.00
    }
  ]
}
```

Validation rules:

- `customerName` is required and max `120` characters
- `customerEmail` is required, must be valid, and max `180` characters
- `shippingAddress` is required and max `500` characters
- At least one item is required
- `productCode` is required and max `50` characters
- `productName` is required and max `180` characters
- `quantity >= 1`
- `unitPrice >= 0.01`

### Order Response

```json
{
  "id": 1,
  "customerName": "Aarav Sharma",
  "customerEmail": "aarav.sharma@example.com",
  "shippingAddress": "221B Baker Street, Kolkata",
  "status": "PENDING",
  "totalAmount": 6298.00,
  "createdAt": "2026-05-09T15:12:12.479",
  "updatedAt": "2026-05-09T15:12:12.479",
  "items": [
    {
      "productCode": "SKU-1001",
      "productName": "Mechanical Keyboard",
      "quantity": 2,
      "unitPrice": 2499.50,
      "lineTotal": 4999.00
    },
    {
      "productCode": "SKU-1002",
      "productName": "Wireless Mouse",
      "quantity": 1,
      "unitPrice": 1299.00,
      "lineTotal": 1299.00
    }
  ]
}
```

### Update Order Status Request

```json
{
  "status": "PROCESSING"
}
```

Valid values for the generic update endpoint:

- `PENDING`
- `PROCESSING`
- `SHIPPED`
- `DELIVERED`

`CANCELLED` must use the cancel API instead.

### Order Status Response

```json
{
  "orderId": 1,
  "status": "PROCESSING"
}
```

### Error Response

```json
{
  "timestamp": "2026-05-09T13:20:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/v1/orders/1/status",
  "details": [
    "status: must be one of [PENDING, PROCESSING, SHIPPED, DELIVERED, CANCELLED]"
  ]
}
```

## API Details

### 1. Create Order

- Method: `POST`
- Endpoint: `/api/v1/orders`
- Description: Creates a new order in `PENDING` state and calculates totals from the submitted items.

Example:

```bash
curl -X POST http://localhost:8090/api/v1/orders ^
  -H "Content-Type: application/json" ^
  -d "{\"customerName\":\"Aarav Sharma\",\"customerEmail\":\"aarav.sharma@example.com\",\"shippingAddress\":\"221B Baker Street, Kolkata\",\"items\":[{\"productCode\":\"SKU-1001\",\"productName\":\"Mechanical Keyboard\",\"quantity\":2,\"unitPrice\":2499.50}]}"
```

### 2. List Orders

- Method: `GET`
- Endpoint: `/api/v1/orders`
- Description: Returns all orders ordered by latest creation time first.
- Optional query param: `status`

Examples:

```text
GET /api/v1/orders
GET /api/v1/orders?status=PENDING
GET /api/v1/orders?status=SHIPPED
```

### 3. Get Order by ID

- Method: `GET`
- Endpoint: `/api/v1/orders/{orderId}`
- Description: Returns the full order, including item lines and totals.

### 4. Get Order Status

- Method: `GET`
- Endpoint: `/api/v1/orders/{orderId}/status`
- Description: Returns only the current status for an order.

### 5. Update Order Status

- Method: `PATCH`
- Endpoint: `/api/v1/orders/{orderId}/status`
- Description: Updates status only when the transition is allowed by business rules.

Examples:

```text
PATCH /api/v1/orders/1/status   { "status": "PROCESSING" }
PATCH /api/v1/orders/1/status   { "status": "SHIPPED" }
PATCH /api/v1/orders/1/status   { "status": "DELIVERED" }
```

### 6. Cancel Order

- Method: `POST`
- Endpoint: `/api/v1/orders/{orderId}/cancel`
- Description: Cancels an order only when its current status is `PENDING`.

## Swagger / OpenAPI

Swagger is configured in [`OpenApiConfig.java`](src/main/java/com/ecommerce/orderprocessing/config/OpenApiConfig.java) with:

- Title: `Order Processing System API`
- Version: `v1`
- Description: `REST API for placing orders and tracking order status.`

OpenAPI annotations are also used across:

- Controller operations
- Request DTOs
- Response DTOs
- Error response models

## Testing

Run tests with:

```powershell
.\mvnw.cmd test
```

Current test coverage includes:

- Order creation
- Order listing
- Fetching by ID
- Fetching status only
- Valid and invalid status transitions
- Order cancellation rules
- Scheduled movement from `PENDING` to `PROCESSING`

## Notes

- Default credentials in `application.properties` are suitable for local development only.
- Timestamps are handled using Java `LocalDateTime`.
- The service returns structured error payloads for validation, business rule, and not-found failures.

# Sping Boot Backend API

Interactive docs (OpenAPI): run the app and open `http://localhost:9090/swagger-ui.html`.

## Authentication

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/v1/auth/signup` | Create an account. `201` with `{id, email, roles}` |
| POST | `/api/v1/auth/login` | Returns `{accessToken, refreshToken, tokenType, expiresIn, businessId, roles}` |

Sign-up body: `firstName`, `lastName`, `email`, `password`, `confirmPassword`. Passwords must be
8-72 characters with an uppercase letter, lowercase letter, number and special character, and are
stored only as BCrypt (salted) hashes.

Every protected endpoint needs both headers from the login response:

```http
Authorization: Bearer <accessToken>
BUSINESS_ID: <businessId>
```

The access token lasts `app.jwt.access-token-ttl-minutes` (15) and carries the user's roles, so a role
change takes effect at the user's next login. The refresh token (`app.jwt.refresh-token-ttl-days`, 7)
is rejected if sent as an access token.

| Status | When |
|--------|------|
| 400 | Invalid input. `errors` maps each field to its message, e.g. `{"errors": {"email": "Invalid email pattern"}}` |
| 401 | Wrong email/password (always `Invalid email or password`), or missing/invalid/expired token on a protected route |
| 403 | Authenticated, but the user's roles do not allow the endpoint |
| 409 | Email already registered |
| 429 | More than `app.rate-limit.auth.max-requests` (10) auth requests per `app.rate-limit.auth.window-seconds` (60) from one IP; see `Retry-After` |

All errors use the body `{"code": 401, "message": "...", "timestamp": "..."}`.

## Roles (RBAC)

Roles are stored in `roles` / `user_roles` (Liquibase `create-roles-table`, `create-user_roles-table`)
and seeded by `seed-roles`.

| Role | Who |
|------|-----|
| `ROLE_PLATFORM_ADMIN` | The client operating the platform; full access |
| `ROLE_BUSINESS_MANAGER` | Assigned automatically on sign-up |
| `ROLE_INVENTORY_MANAGER` | Users a Business Manager invites |

Roles are hierarchical: **PLATFORM_ADMIN > BUSINESS_MANAGER > INVENTORY_MANAGER**. An endpoint open to a
role is also open to every role above it.

### Roles per endpoint

| Endpoint | Minimum role |
|----------|--------------|
| `POST /api/v1/auth/signup`, `POST /api/v1/auth/login` | Public |
| `/swagger-ui.html`, `/v3/api-docs/**` | Public |
| `GET /api/inventory/items`, `GET /api/inventory/items/{id}`, `POST /api/inventory/items`, `PUT /api/inventory/items/{id}`, `GET /api/inventory/categories` | `ROLE_INVENTORY_MANAGER` |
| `GET, POST /api/v1/equipment` | `ROLE_BUSINESS_MANAGER` |
| `GET /api/v1/expenses`, `GET /api/v1/expenses/options/equipment`, `GET /api/v1/expenses/options/inventory`, `POST /api/v1/expenses/maintenance`, `POST /api/v1/expenses/inventory`, `GET, POST /api/v1/expenses/others` | `ROLE_BUSINESS_MANAGER` |
| `GET /api/v1/expense/history/category` | `ROLE_BUSINESS_MANAGER` |
| `GET /api/v1/admin/users/{userId}/roles` | `ROLE_PLATFORM_ADMIN` |
| `POST /api/v1/admin/users/{userId}/roles` body `{"role": "ROLE_INVENTORY_MANAGER"}` | `ROLE_PLATFORM_ADMIN` |
| `DELETE /api/v1/admin/users/{userId}/roles/{role}` | `ROLE_PLATFORM_ADMIN` |
| Anything else | Any authenticated user |

The rules live in `SecurityConfig`; keep this table in sync with them.

Removing `ROLE_PLATFORM_ADMIN` from the last user who has it returns `409`. Every role change
(including the default role at sign-up, with a `NULL` actor) is written to `role_audit_logs`.

There is no seeded admin user. Grant the first one directly in the database:

```sql
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'admin@example.com' AND r.name = 'ROLE_PLATFORM_ADMIN';
```

### Tests

`AuthFlowIntegrationTest` and the other `@SpringBootTest` classes need the MySQL configured in
`application.properties` (`database.*`). The rest run without a database:

```powershell
.\mvnw.cmd '-Dtest=AuthControllerTest,SecurityAuthorizationTest,RateLimitFilterTest,JwtServiceTest,RoleServiceTest,AuthenticationServiceTest,AuthorizationServiceTest' test
```

## Equipment APIs

Both endpoints require the existing JWT authentication headers:

```http
Authorization: Bearer <access-token>
BUSINESS_ID: <business-id-used-at-login>
```

`GET /api/v1/equipment` returns the authenticated user's business equipment, newest
first. A business without equipment receives `[]` with HTTP 200.

`POST /api/v1/equipment` accepts:

```json
{
  "name": "Oven",
  "company": "Samsung",
  "cost": 1200.50
}
```

Name and company are required, trimmed, and limited to 50 and 255 characters.
Cost must be positive, with at most 13 integer digits and two decimal places.
Successful creation returns HTTP 201 and the saved record:

```json
{
  "id": 1,
  "name": "Oven",
  "company": "Samsung",
  "cost": 1200.50,
  "createdAt": "2026-10-20T12:00:00Z",
  "createdBy": "owner@example.com"
}
```

The backend determines business membership and creator email from the authenticated
user. The request cannot select another business or creator. Invalid requests
return HTTP 400 using the standard `code`, `message`, `timestamp` error
format. Authenticated users without business membership receive HTTP 403.

The equipment table is created by the existing `create-equipment-table` Liquibase
changeset. No additional migration or seed records are required.

Frontend integration: fetch on equipment screen entry; await the POST before
adding its returned record to the list and clearing the form. Retain entered
values on error and use each saved record's `id` as its list key.

Run the equipment controller and service tests with:

```powershell
.\mvnw.cmd '-Dtest=EquipmentServiceImplTest,EquipmentControllerTest' test
```

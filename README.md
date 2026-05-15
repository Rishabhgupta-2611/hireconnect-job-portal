h# HireConnect Backend Microservices

A production-grade job portal backend built with **Spring Boot 3**, **Spring Cloud**, and **Java 21**. The system is composed of 9 independently deployable microservices orchestrated via Netflix Eureka and Spring Cloud Gateway, with asynchronous event-driven communication through RabbitMQ.

---

## Architecture Diagram

```mermaid
flowchart LR
    Frontend["Angular Frontend\n:4200"] --> Gateway["API Gateway\n:8080"]

    Gateway --> Auth["Auth Service\n:8081"]
    Gateway --> Profile["Profile Service\n:8082"]
    Gateway --> Job["Job Service\n:8083"]
    Gateway --> Application["Application Service\n:8084"]
    Gateway --> Interview["Interview Service\n:8085"]
    Gateway --> Notification["Notification Service\n:8086"]
    Gateway --> Subscription["Subscription Service\n:8087"]
    Gateway --> Analytics["Analytics Service\n:8088"]

    Auth --> DB[("PostgreSQL\n:5432")]
    Profile --> DB
    Job --> DB
    Application --> DB
    Interview --> DB
    Notification --> DB
    Subscription --> DB

    Auth -->|"user.created event"| RMQ[("RabbitMQ\n:5672")]
    Application -->|"application events"| RMQ
    Interview -->|"interview events"| RMQ
    Job -->|"job events"| RMQ
    RMQ -->|"consumes events"| Notification
    RMQ -->|"user.created"| Profile

    Notification -->|"email alerts"| SMTP["Gmail SMTP"]
    Profile --> Redis[("Redis\n:6379")]
    Job --> ES[("Elasticsearch\n:9200")]

    Application -->|"REST: fetch job details"| Job
    Job -->|"REST: check subscription limits"| Subscription
    Analytics -->|"REST: aggregate data"| Job
    Analytics -->|"REST: aggregate data"| Application

    Auth --> Eureka["Eureka Server\n:8761"]
    Profile --> Eureka
    Job --> Eureka
    Application --> Eureka
    Interview --> Eureka
    Notification --> Eureka
    Subscription --> Eureka
    Analytics --> Eureka
    Gateway --> Eureka
```

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Framework | Spring Boot 3, Spring Cloud 2024.x |
| Language | Java 21 |
| Gateway | Spring Cloud Gateway MVC |
| Discovery | Netflix Eureka |
| Database | PostgreSQL 15 |
| Messaging | RabbitMQ 3 (with management UI) |
| Caching | Redis 7 |
| Search | Elasticsearch 8.15 |
| Security | Spring Security, JWT (HMAC-SHA), GitHub OAuth2, BCrypt |
| API Docs | SpringDoc OpenAPI 3 (Swagger UI) |
| Migration | Flyway (auth-service), JPA ddl-auto (other services) |
| Testing | JUnit 5, Mockito, Spring Boot Test, Testcontainers |
| Code Quality | SonarQube, JaCoCo |
| Build | Maven multi-module |
| Containerization | Docker, Docker Compose |

---

## Microservices

| Service | Port | Description |
|---------|------|-------------|
| **discovery-server** | 8761 | Netflix Eureka service registry |
| **api-gateway** | 8080 | Single entry point — JWT validation, CORS, load-balanced routing via `lb://` |
| **auth-service** | 8081 | User registration, login, JWT issuance, refresh tokens, GitHub OAuth, admin user management |
| **profile-service** | 8082 | Candidate/recruiter profiles, resume upload/parse, saved jobs |
| **job-service** | 8083 | Job CRUD, search/filter with pagination, Elasticsearch indexing, view counting |
| **application-service** | 8084 | Job applications, status pipeline (APPLIED → SHORTLISTED → OFFERED/REJECTED), withdrawal |
| **interview-service** | 8085 | Interview scheduling, confirm/reschedule/cancel/complete, recruiter feedback |
| **notification-service** | 8086 | In-app notifications, email delivery, RabbitMQ event consumers, direct messaging |
| **subscription-service** | 8087 | Subscription plans (Free/Professional/Enterprise), invoices, renewal, plan limits |
| **analytics-service** | 8088 | Recruiter dashboards, per-job metrics, platform-wide admin analytics (stateless — no DB) |

## Infrastructure

| Component | Port(s) | Purpose |
|-----------|---------|---------|
| **PostgreSQL** | 5432 | Shared database instance (`hireconnect_db`) with logical schema isolation |
| **RabbitMQ** | 5672 / 15672 | Async event bus (management UI on 15672) |
| **Redis** | 6379 | Profile caching (used by profile-service) |
| **Elasticsearch** | 9200 | Job search indexing (used by job-service) |

---

## Database & Schema Strategy

All services share a single PostgreSQL instance (`hireconnect_db`) but use **logical schema isolation**:

- **auth-service**: Uses `auth_schema` with Flyway migrations (`db/migration/V1__init_auth_schema.sql`)
- **Other services**: Each service manages its own tables via JPA `ddl-auto`
  - Default profile: `validate`
  - Local profile: `update`
  - Docker profile: `update`

The `docker/postgres/init.sql` script bootstraps the `auth_schema` on first container creation. Other service tables are auto-created by Hibernate when running with the `docker` or `local` profile.

---

## Environment & Profile Strategy

### Configuration Files Per Service

| File | Purpose |
|------|---------|
| `application.yml` | Base config with defaults and env variable placeholders |
| `application-local.yml` | Local IDE development (`ddl-auto: update`, localhost URLs) |
| `application-docker.yml` | Docker Compose deployment (container hostnames, `ddl-auto: update`) |
| `application-test.yml` | Test profile (H2 or embedded DB, mocked dependencies) |

### Root `.env` File

The `docker-compose.yml` reads environment variables from `.env` in the project root. A template is provided:

```bash
# Copy and fill in your values
cp .env.example .env
```

Key variables in `.env`:

| Variable | Purpose |
|----------|---------|
| `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | Database credentials |
| `JWT_SECRET` | HMAC signing key for JWT tokens |
| `JWT_EXPIRATION` | Access token TTL in milliseconds (default: 3600000 = 1 hour) |
| `GITHUB_CLIENT_ID` / `GITHUB_CLIENT_SECRET` | GitHub OAuth app credentials |
| `GITHUB_REDIRECT_URI` | OAuth callback URL |
| `FRONTEND_URL` | Angular app origin for redirects |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | Comma-separated allowed origins |
| `SPRING_RABBITMQ_USERNAME` / `SPRING_RABBITMQ_PASSWORD` | RabbitMQ credentials |
| `APP_SEED_ENABLED` | Enable/disable seed data on startup |
| `COOKIE_SECURE` | `true` for HTTPS deployments, `false` for localhost |

---

## Docker Compose

### Start Infrastructure Only

```bash
docker-compose up -d postgres redis rabbitmq elasticsearch
```

### Start Everything

```bash
docker-compose up --build -d
```

### Service Startup Order

Docker Compose handles dependencies via `depends_on` with health checks:

1. **postgres**, **redis**, **rabbitmq**, **elasticsearch** (infrastructure)
2. **discovery-server** (Eureka)
3. **api-gateway**, **auth-service**, **profile-service**, **job-service**
4. **application-service** (depends on job-service health)
5. **interview-service** (depends on application-service health)
6. **analytics-service**, **notification-service**, **subscription-service**

---

## Local IDE Run (IntelliJ / STS / Eclipse)

1. Start infrastructure containers:
   ```bash
   docker-compose up -d postgres redis rabbitmq elasticsearch
   ```

2. Set active profile to `local` in your IDE run configuration:
   ```
   -Dspring.profiles.active=local
   ```

3. Start services **in order**:
   1. `DiscoveryServerApplication` (wait until Eureka dashboard loads at http://localhost:8761)
   2. `ApiGatewayApplication`
   3. `AuthServiceApplication`
   4. All remaining services (any order)

4. Verify all services are registered at http://localhost:8761

---

## Swagger / OpenAPI

Each service exposes Swagger UI. Access via direct service ports:

| Service | Swagger UI URL |
|---------|---------------|
| auth-service | http://localhost:8081/swagger-ui.html |
| profile-service | http://localhost:8082/swagger-ui.html |
| job-service | http://localhost:8083/swagger-ui.html |
| application-service | http://localhost:8084/swagger-ui.html |
| interview-service | http://localhost:8085/swagger-ui.html |
| notification-service | http://localhost:8086/swagger-ui.html |
| subscription-service | http://localhost:8087/swagger-ui.html |
| analytics-service | http://localhost:8088/swagger-ui.html |

> **Tip:** For end-to-end testing via the gateway (port 8080), use Postman or cURL with a valid JWT `Authorization: Bearer <token>` header.

---

## Auth & JWT Flow

### Registration & Login

1. Client sends `POST /api/v1/auth/register` or `POST /api/v1/auth/login`.
2. Auth-service validates credentials (BCrypt) and issues a JWT access token + refresh token.
3. Tokens are returned in the JSON response body **and** set as HttpOnly cookies (`access_token`, `refresh_token`).
4. JWT claims contain: `sub` (email), `userId`, `role`, `iat`, `exp`.

### Token Refresh

- `POST /api/v1/auth/refresh` — reads refresh token from request body or HttpOnly cookie.
- Returns a new access token + refresh token pair (body + cookies).

### Gateway JWT Filter

- The `JwtAuthenticationFilter` intercepts all requests (except public endpoints).
- Reads JWT from `Authorization: Bearer` header or `access_token` cookie.
- Validates signature, extracts email + role, sets `SecurityContext`.
- Injects/normalizes the `Authorization` header for downstream services.

### GitHub OAuth

1. Frontend redirects to GitHub: `GET /oauth2/authorization/github`
2. GitHub redirects back to: `GET /login/oauth2/code/github`
3. Auth-service exchanges code for GitHub user info, creates/updates user, issues JWT.
4. User is redirected to `FRONTEND_URL/auth/callback` with tokens.

### Role-Based Access

All services enforce role-based access using `@PreAuthorize`:

| Role | Access Level |
|------|-------------|
| `CANDIDATE` | Own profile, applications, interviews, saved jobs, messaging |
| `RECRUITER` | Own profile, jobs, applications for own jobs, interviews, subscriptions, analytics, messaging |
| `ADMIN` | Full platform access — all users, jobs, applications, interviews, subscriptions, analytics, notifications |

---

## Inter-Service Communication

### REST (Synchronous)

| Caller | Callee | Purpose |
|--------|--------|---------|
| application-service | job-service | Fetch job details + recruiter ID when submitting an application |
| job-service | subscription-service | Check recruiter's subscription limits before creating a job |
| analytics-service | job-service | Fetch recruiter's jobs for analytics aggregation |
| analytics-service | application-service | Fetch application data for pipeline metrics |
| notification-service | profile-service | Enrich messages with sender/receiver display names |

### RabbitMQ (Asynchronous Events)

| Producer | Exchange / Queue | Consumer | Event |
|----------|-----------------|----------|-------|
| auth-service | `user.created` queue | profile-service | Auto-create profile skeleton on registration |
| application-service | `application` queue | notification-service | Notify on application submit/status change |
| interview-service | `interview` queue | notification-service | Notify on interview schedule/reschedule/cancel |
| job-service | `job` queue | notification-service | Notify on job status changes |

### Redis

Used by **profile-service** for caching profile lookups (configured in `application-docker.yml`).

### Elasticsearch

Used by **job-service** for full-text job search indexing. Supports reindexing on startup via `APP_SEARCH_REINDEX_ON_STARTUP=true`.

---

## Business Flows

### 1. Register / Login
`POST /auth/register` → auth-service creates user → publishes `user.created` event → profile-service auto-creates profile → auth returns JWT

### 2. Candidate Profile + Resume
`GET /profiles/me` → view profile | `PUT /profiles/candidates/{userId}` → update | `POST /profiles/resume` → upload PDF | `POST /profiles/resume/parse` → extract text from PDF

### 3. Job Posting (with Subscription Check)
Recruiter calls `POST /jobs` → job-service calls `GET /subscriptions/recruiter/{id}/limits` on subscription-service → if within limit, job is created with status `OPEN`

### 4. Candidate Apply
`POST /applications` → application-service fetches job details from job-service → validates job is OPEN → creates application with status `APPLIED` → publishes RabbitMQ event → notification-service creates in-app notification

### 5. Recruiter Shortlist / Reject
`PATCH /applications/{id}/status` with `{"status": "SHORTLISTED"}` or `{"status": "REJECTED"}` → ownership verified → status updated → event published

### 6. Interview Scheduling
`POST /interviews` → interview-service validates application exists → creates interview with status `SCHEDULED` → publishes event → candidate receives notification | Candidate confirms: `PATCH /interviews/{id}/confirm` | Recruiter completes: `PATCH /interviews/{id}/complete` | Feedback: `PATCH /interviews/{id}/feedback`

### 7. Notifications & Email
RabbitMQ events automatically create in-app notifications. Admin can manually send notifications via `POST /notifications` (in-app) or `POST /notifications/email` (email via Gmail SMTP). Email delivery is opt-in (`APP_NOTIFICATIONS_MAIL_ENABLED`).

### 8. Messaging
Direct candidate ↔ recruiter messaging via `POST /notifications/messages` | Conversation view: `GET /notifications/messages/conversation/{userId}` | Mark read: `PATCH /notifications/messages/{id}/read`

### 9. Analytics
Recruiter: `GET /analytics/recruiter/me` → aggregates job + application data | Admin: `GET /analytics/admin` → platform-wide summary | Per-job: `GET /analytics/jobs/{jobId}` | All support date range filters (`from`, `to`)

### 10. Admin Management
Users: `GET /auth/admin/users`, `PATCH /auth/admin/users/{id}/suspend`, `PATCH /auth/admin/users/{id}/activate` | Jobs: full CRUD via job-service | Applications/Interviews: read-only oversight | Subscriptions/Invoices: read-only | Notifications: full CRUD + retry

---

## API Endpoint Summary

### Auth Service (`/api/v1/auth`)
| Method | Path | Role | Description |
|--------|------|------|-------------|
| POST | `/register` | Public | Register new user |
| POST | `/login` | Public | Login with credentials |
| POST | `/logout` | Authenticated | Logout and clear tokens |
| POST | `/refresh` | Public | Refresh access token |
| GET | `/validate` | Internal | Validate token and return user info |
| GET | `/admin/users` | ADMIN | List all users |
| PATCH | `/admin/users/{id}/suspend` | ADMIN | Suspend user |
| PATCH | `/admin/users/{id}/activate` | ADMIN | Activate user |

### Profile Service (`/api/v1/profiles`)
| Method | Path | Role | Description |
|--------|------|------|-------------|
| POST | `/` | CANDIDATE/RECRUITER | Create profile |
| GET | `/me` | CANDIDATE/RECRUITER | Get own profile |
| GET/PUT/DELETE | `/candidates/{userId}` | Varies | CRUD candidate profile |
| GET/PUT/DELETE | `/recruiters/{userId}` | Varies | CRUD recruiter profile |
| POST | `/resume` | CANDIDATE | Upload resume PDF |
| POST | `/resume/parse` | CANDIDATE | Parse resume text |
| GET/POST/DELETE | `/saved-jobs/{jobId}` | CANDIDATE | Manage saved jobs |
| GET | `/resumes/{userId}/{filename}` | Public | Serve resume file |

### Job Service (`/api/v1/jobs`)
| Method | Path | Role | Description |
|--------|------|------|-------------|
| POST | `/` | RECRUITER | Create job |
| GET | `/` | Public | Browse/search/filter jobs (paginated) |
| GET | `/me` | RECRUITER | Get own jobs |
| GET | `/{jobId}` | Public | Get job details |
| PUT | `/{jobId}` | RECRUITER | Update job |
| PATCH | `/{jobId}/status` | RECRUITER/ADMIN | Change job status |
| DELETE | `/{jobId}` | RECRUITER/ADMIN | Soft-delete job |

### Application Service (`/api/v1/applications`)
| Method | Path | Role | Description |
|--------|------|------|-------------|
| POST | `/` | CANDIDATE | Submit application |
| GET | `/` | ADMIN | List all applications |
| GET | `/candidate/me` | CANDIDATE | Get own applications |
| GET | `/recruiter/me` | RECRUITER | Get applications for own jobs |
| GET | `/job/{jobId}` | RECRUITER/ADMIN | Get applications by job |
| GET | `/{id}` | Varies | Get application by ID |
| PATCH | `/{id}/status` | RECRUITER/ADMIN | Update application status |
| PATCH | `/{id}/withdraw` | CANDIDATE | Withdraw application |

### Interview Service (`/api/v1/interviews`)
| Method | Path | Role | Description |
|--------|------|------|-------------|
| POST | `/` | RECRUITER | Schedule interview |
| PATCH | `/{id}/confirm` | CANDIDATE | Confirm interview |
| PATCH | `/{id}/reschedule` | CANDIDATE/RECRUITER | Reschedule |
| PATCH | `/{id}/cancel` | CANDIDATE/RECRUITER | Cancel |
| PATCH | `/{id}/complete` | RECRUITER | Mark completed |
| PATCH | `/{id}/feedback` | RECRUITER | Add/update feedback |
| GET | `/candidate/me` | CANDIDATE | Get own interviews |
| GET | `/recruiter/me` | RECRUITER | Get own interviews |
| GET | `/admin/all` | ADMIN | Get all interviews |

### Notification Service (`/api/v1/notifications`)
| Method | Path | Role | Description |
|--------|------|------|-------------|
| GET | `/me` | Authenticated | Get own notifications |
| GET | `/me/unread-count` | Authenticated | Get unread count |
| PATCH | `/{id}/read` | Authenticated | Mark as read |
| PATCH | `/read-all` | Authenticated | Mark all as read |
| DELETE | `/{id}` | Authenticated | Delete notification |
| POST | `/` | ADMIN | Create notification |
| POST | `/email` | Authenticated | Send email |
| POST | `/messages` | CANDIDATE/RECRUITER | Send direct message |
| GET | `/messages/me` | CANDIDATE/RECRUITER | Get own messages |
| GET | `/messages/conversation/{userId}` | CANDIDATE/RECRUITER | Get conversation |

### Subscription Service (`/api/v1/subscriptions`, `/api/v1/invoices`)
| Method | Path | Role | Description |
|--------|------|------|-------------|
| GET | `/subscriptions/plans` | Public | List available plans |
| POST | `/subscriptions` | RECRUITER | Subscribe to plan |
| GET | `/subscriptions/me` | RECRUITER | Get current subscription |
| PATCH | `/{id}/plan` | RECRUITER | Change plan |
| PATCH | `/{id}/cancel` | RECRUITER | Cancel subscription |
| PATCH | `/{id}/renew` | RECRUITER | Renew subscription |
| GET | `/invoices/me` | RECRUITER | Get own invoices |
| GET | `/invoices` | ADMIN | Get all invoices |

### Analytics Service (`/api/v1/analytics`)
| Method | Path | Role | Description |
|--------|------|------|-------------|
| GET | `/recruiter/me` | RECRUITER | Own analytics summary |
| GET | `/recruiter/me/jobs` | RECRUITER | Per-job analytics list |
| GET | `/jobs/{jobId}` | RECRUITER | Single job analytics |
| GET | `/admin` | ADMIN | Platform-wide analytics |

---

## Build & Test Commands

### Maven Build

```bash
# Build all services (skip tests for speed)
mvn clean install -DskipTests

# Build a specific service
mvn clean install -pl auth-service -DskipTests
```

### Run Tests

```bash
# Run all tests across all services
mvn clean test

# Run tests for a specific service
mvn clean test -pl job-service

# Run with coverage report (JaCoCo)
mvn clean verify
```

### Docker Compose

```bash
# Full stack build and start
docker-compose up --build -d

# View logs
docker-compose logs -f api-gateway

# Stop everything
docker-compose down

# Stop and remove volumes (clean reset)
docker-compose down -v
```

### SonarQube Analysis

```bash
# Ensure SonarQube is running on localhost:9000
# Build first, then scan
mvn clean verify
mvn sonar:sonar -Dsonar.host.url=http://localhost:9000 -Dsonar.token=YOUR_TOKEN

# Or use the sonar-scanner CLI with sonar-project.properties
sonar-scanner
```

---

## Troubleshooting

### PostgreSQL Timezone Issue

Services are configured with `hibernate.jdbc.time_zone: Asia/Kolkata`. If timestamps appear incorrect:
- Ensure your PostgreSQL instance timezone matches, or
- Override via env variable: `SPRING_JPA_PROPERTIES_HIBERNATE_JDBC_TIME_ZONE=UTC`

### Docker Service Not Starting

- Check logs: `docker-compose logs <service-name>`
- Ensure infrastructure health checks pass: `docker-compose ps`
- Common cause: services starting before PostgreSQL/RabbitMQ are healthy. The `depends_on` + `condition: service_healthy` should handle this, but increase `start_period` if your machine is slow.

### RabbitMQ Connection Refused

- Verify RabbitMQ is running: `docker-compose ps rabbitmq`
- Check credentials in `.env` match `SPRING_RABBITMQ_USERNAME` / `SPRING_RABBITMQ_PASSWORD`
- Management UI: http://localhost:15672 (default: guest/guest)

### Redis Connection Issue

- Verify Redis is running: `docker-compose ps redis`
- Redis runs without authentication by default. Check `SPRING_REDIS_HOST` is set to `redis` (Docker) or `localhost` (local).

### Elasticsearch Out of Memory (Exit 137)

Elasticsearch requires significant memory. Ensure Docker has at least **4GB RAM** allocated:
- Docker Desktop → Settings → Resources → Memory ≥ 4096 MB
- ES is configured with `-Xms512m -Xmx512m` in docker-compose.yml

### CORS Errors from Frontend

- Gateway CORS is configured in `SecurityConfig.java` using `allowedOriginPatterns`.
- Ensure `CORS_ALLOWED_ORIGIN_PATTERNS` in `.env` includes your frontend origin.
- The gateway sets `allowCredentials: true` and exposes the `Authorization` header.

### Swagger UI Not Opening

- Swagger is available on direct service ports only (not through gateway).
- URL pattern: `http://localhost:<port>/swagger-ui.html`
- Ensure the service is running and registered in Eureka.

### JWT 401 / 403 Errors

**401 Unauthorized:**
- Token missing, expired, or malformed.
- Check `Authorization: Bearer <token>` header is present.
- Gateway `shouldNotFilter()` may be skipping JWT validation for your path — check `JwtAuthenticationFilter.java`.

**403 Forbidden:**
- Token is valid but role doesn't match `@PreAuthorize` annotation.
- Verify the JWT contains the correct role claim.
- Admin endpoints require `ROLE_ADMIN`, recruiter endpoints require `ROLE_RECRUITER`, etc.

### Environment Variable Not Applied

- Docker: Variables are read from `.env` file in the project root.
- Local: Use `-D` flags or IDE env config with `spring.profiles.active=local`.
- Check precedence: CLI args > env vars > `application-{profile}.yml` > `application.yml`.

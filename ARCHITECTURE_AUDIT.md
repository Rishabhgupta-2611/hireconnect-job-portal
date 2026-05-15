# HireConnect Backend Full Architecture Audit & Diagram Generation Dataset

## SECTION 1 — EXECUTIVE ARCHITECTURE SUMMARY

### Overview
HireConnect is a **microservices-based job portal** with 8 domain services + 1 API Gateway + 1 Discovery Server, built on Spring Boot 3 / Java 21. The Angular 21 SPA communicates exclusively through the API Gateway.

### Architecture Style
- **Microservices** with service-per-domain decomposition
- **API Gateway pattern** (Spring Cloud Gateway MVC) — single entry point on port 8080
- **Service Registry** (Netflix Eureka) — dynamic service discovery via `lb://` URIs
- **Event-driven** (RabbitMQ) — async inter-service communication for notifications
- **Synchronous REST** — for inter-service queries (job details, subscription limits, analytics aggregation)
- **CQRS-lite** — analytics-service is read-only, aggregating from job-service + application-service

### Key Architectural Patterns
1. **Gateway JWT Filter** — centralized authentication at gateway, forwarded via `Authorization` header mutation
2. **Per-service SecurityConfig** — each service independently validates JWT and enforces `@PreAuthorize` RBAC
3. **Domain Event Publishing** — auth→profile (user.created), application/interview/job→notification (topic exchange)
4. **Shared Database Instance** — single PostgreSQL with logical table isolation (no cross-service foreign keys)
5. **Profile Inheritance** — `UserProfile` (MappedSuperclass) → `CandidateProfile` / `RecruiterProfile`

### Security Summary
- JWT HMAC-SHA tokens issued by auth-service, validated at gateway + each downstream service
- HttpOnly cookies (`access_token`, `refresh_token`) + `Authorization: Bearer` header dual-mode
- BCrypt password hashing, GitHub OAuth2 integration
- Role-based: CANDIDATE, RECRUITER, ADMIN with `@PreAuthorize` on every endpoint
- CSRF disabled, CORS configured via gateway `allowedOriginPatterns`
- No rate limiting, no CSRF tokens

### Scalability Summary
- Eureka-based horizontal scaling with `lb://` load balancing
- Redis caching for profile-service
- Elasticsearch for job search indexing
- analytics-service is stateless (no DB) — can scale independently
- No circuit breakers currently implemented

---

## SECTION 2 — COMPLETE MICROSERVICE INVENTORY

### 2.1 Discovery Server (Eureka)
- **Port:** 8761
- **Responsibility:** Service registry and discovery
- **Database:** None
- **Entities:** None
- **Security:** No JWT — standalone
- **Dependencies:** None (must start first)
- **Key Config:** `@EnableEurekaServer`

### 2.2 API Gateway
- **Port:** 8080
- **Responsibility:** Single entry point, JWT validation, CORS, load-balanced routing
- **Database:** None
- **Entities:** None
- **Key APIs:** Routes all `/api/v1/**` to downstream services via `lb://`
- **Security:** `JwtAuthenticationFilter` (OncePerRequestFilter) validates JWT from header or cookie, mutates `Authorization` header for downstream
- **Public endpoints:** `/api/v1/auth/**`, `/oauth2/**`, `/login/**`, `/actuator/health`, `/uploads/**`, `/api/v1/profiles/resumes/**`, `GET /api/v1/jobs/**`
- **Dependencies:** discovery-server
- **CORS:** Reads `app.cors.allowed-origin-patterns` from env, supports wildcards

**Gateway Route Table:**

| Route ID | Path Predicate | Target Service |
|----------|---------------|----------------|
| auth-service | `/api/v1/auth/**`, `/oauth2/**`, `/login/**` | lb://auth-service |
| profile-service-uploads | `/uploads/**` | lb://profile-service |
| profile-service | `/api/v1/profiles/**` | lb://profile-service |
| job-service | `/api/v1/jobs/**` | lb://job-service |
| application-service | `/api/v1/applications/**` | lb://application-service |
| analytics-service | `/api/v1/analytics/**` | lb://analytics-service |
| interview-service | `/api/v1/interviews/**` | lb://interview-service |
| notification-service | `/api/v1/notifications/**` | lb://notification-service |
| subscription-service | `/api/v1/subscriptions/**`, `/api/v1/invoices/**` | lb://subscription-service |

### 2.3 Auth Service
- **Port:** 8081
- **Responsibility:** Registration, login, JWT issuance, refresh tokens, GitHub OAuth, admin user management
- **Database:** PostgreSQL `auth_schema` (Flyway-managed)
- **Entities:** `UserCredential` (user_credentials), `RefreshToken` (refresh_tokens)
- **Enums:** `UserRole` (CANDIDATE, RECRUITER, ADMIN), `Provider` (LOCAL, GITHUB)
- **Key Fields:** id (UUID), email, password (BCrypt), role, provider, mobileNumber, createdAt, lastLoginAt, active
- **Key APIs:**
  - `POST /register` — create user + publish UserCreatedEvent
  - `POST /login` — authenticate + return JWT + set cookies
  - `POST /refresh` — refresh token rotation
  - `POST /logout` — clear cookies
  - `GET /validate` — validate token, return user info
  - `GET /admin/users` — list all users (ADMIN)
  - `PATCH /admin/users/{id}/suspend` — suspend user (ADMIN)
  - `PATCH /admin/users/{id}/activate` — activate user (ADMIN)
- **RabbitMQ:** PRODUCER — publishes `UserCreatedEvent` to `user.created.exchange` with routing key `user.created`
- **REST Client:** `NotificationClient` — calls notification-service
- **Dependencies:** PostgreSQL, RabbitMQ, Eureka

### 2.4 Profile Service
- **Port:** 8082
- **Responsibility:** Candidate/recruiter profiles, resume upload/parse/serve, saved jobs
- **Database:** PostgreSQL (JPA ddl-auto, no Flyway)
- **Entities:**
  - `UserProfile` (MappedSuperclass) — profileId, userId, fullName, email, mobile, active, createdAt, updatedAt
  - `CandidateProfile` (candidate_profiles) — extends UserProfile + location, bio, skills, experience, dob, gender, resumeUrl, resumeName, addresses
  - `RecruiterProfile` (recruiter_profiles) — extends UserProfile + company, designation, etc.
  - `SavedJob` (saved_jobs) — userId + jobId bookmark
  - `Address` (@Embeddable) — embedded in CandidateProfile
- **Key APIs:**
  - `POST /profiles` — create profile
  - `GET /profiles/me` — own profile
  - `GET/PUT/DELETE /profiles/candidates/{userId}` — candidate CRUD
  - `GET/PUT/DELETE /profiles/recruiters/{userId}` — recruiter CRUD
  - `POST /profiles/resume` — upload resume file
  - `POST /profiles/resume/parse` — extract text from PDF
  - `GET /profiles/resumes/{userId}/{filename}` — serve resume file (PUBLIC)
  - `GET/POST/DELETE /profiles/saved-jobs/{jobId}` — saved jobs
- **RabbitMQ:** CONSUMER — listens `user.created.queue` (currently logs only, no auto-create)
- **Redis:** Used for profile caching
- **REST Client:** `JobServiceClient` — fetches job details for saved jobs
- **File Storage:** Local filesystem, Docker volume `profile_service_uploads`
- **Dependencies:** PostgreSQL, Redis, RabbitMQ, Eureka

### 2.5 Job Service
- **Port:** 8083
- **Responsibility:** Job CRUD, search/filter with pagination, Elasticsearch indexing, subscription limit enforcement
- **Database:** PostgreSQL (JPA ddl-auto)
- **Entities:**
  - `Job` (jobs) — jobId (Long, auto-increment), title, category, type, location, minSalary, maxSalary, description, skills (ElementCollection → job_skills), experienceRequired, postedBy (UUID), status, postedAt, company, viewCount
- **Enums:** `JobStatus` (OPEN, PAUSED, CLOSED, DELETED), `JobType` (FULL_TIME, PART_TIME, INTERNSHIP, CONTRACT, REMOTE, HYBRID, APPRENTICESHIP)
- **Key APIs:**
  - `POST /jobs` — create job (checks subscription limits)
  - `GET /jobs` — public search/filter/paginate
  - `GET /jobs/me` — recruiter's own jobs
  - `GET /jobs/{jobId}` — job detail (increments viewCount)
  - `PUT /jobs/{jobId}` — update job
  - `PATCH /jobs/{jobId}/status` — change status
  - `DELETE /jobs/{jobId}` — soft-delete
  - `GET /jobs/recruiter/{recruiterId}` — jobs by recruiter (internal)
  - `GET /jobs/{jobId}/recruiter-id` — get recruiter UUID (internal)
- **RabbitMQ:** PRODUCER — `JobNotificationProducer` sends plain String to `job-notification-queue` (direct queue, no exchange)
- **Elasticsearch:** Job indexing and search
- **REST Client:** `SubscriptionServiceClient` — checks recruiter subscription limits before job creation
- **Dependencies:** PostgreSQL, Elasticsearch, RabbitMQ, Eureka

### 2.6 Application Service
- **Port:** 8084
- **Responsibility:** Job applications, status pipeline, withdrawal
- **Database:** PostgreSQL (JPA ddl-auto)
- **Entities:**
  - `Application` (applications) — applicationId (UUID), jobId (Long), candidateId (UUID), recruiterId (UUID), appliedAt, updatedAt, status, coverLetter, resumeUrl
  - Indexes: candidate_id, job_id, recruiter_id
  - Unique constraint: (job_id, candidate_id)
- **Enums:** `ApplicationStatus` (APPLIED, SHORTLISTED, INTERVIEW_SCHEDULED, OFFERED, REJECTED, WITHDRAWN)
- **Status Transitions:** APPLIED → SHORTLISTED → INTERVIEW_SCHEDULED → OFFERED/REJECTED; APPLIED/SHORTLISTED/INTERVIEW_SCHEDULED → WITHDRAWN
- **Key APIs:**
  - `POST /applications` — submit (fetches recruiterID from job-service, resolves resume from profile-service)
  - `GET /applications/candidate/me` — own applications
  - `GET /applications/recruiter/me` — recruiter's applications
  - `GET /applications/job/{jobId}` — by job
  - `PATCH /applications/{id}/status` — update status (RECRUITER/ADMIN)
  - `PUT /applications/{id}/withdraw` — withdraw (CANDIDATE)
  - `GET /applications/{id}` — by ID
  - `GET /applications/status/{status}` — by status
  - `GET /applications/job/{jobId}/count` — count by job
- **RabbitMQ:** PRODUCER — publishes to `notification.exchange` (TopicExchange) with routing keys: `application.submitted`, `application.status.updated`, `application.withdrawn`
- **REST Clients:** `JobServiceClient` (fetch recruiter ID), `ProfileServiceClient` (fetch candidate resume URL)
- **Dependencies:** PostgreSQL, RabbitMQ, job-service (REST), profile-service (REST), Eureka

### 2.7 Interview Service
- **Port:** 8085
- **Responsibility:** Interview lifecycle — schedule, confirm, reschedule, cancel, complete, feedback
- **Database:** PostgreSQL (JPA ddl-auto)
- **Entities:**
  - `Interview` (interviews) — interviewId (UUID), applicationId (UUID), candidateId (UUID), recruiterId (UUID), scheduledAt, mode, meetingLink, location, status, notes, feedback, createdAt, updatedAt
  - Indexes: application_id, candidate_id, recruiter_id, scheduled_at
- **Enums:** `InterviewStatus` (SCHEDULED, CONFIRMED, RESCHEDULED, CANCELLED, COMPLETED), `InterviewMode` (ONLINE, IN_PERSON, HYBRID)
- **Key APIs:**
  - `POST /interviews` — schedule (validates application is SHORTLISTED, checks recruiter slot conflicts)
  - `PATCH /interviews/{id}/confirm` — candidate confirms
  - `PATCH /interviews/{id}/reschedule` — either party
  - `PATCH /interviews/{id}/cancel` — either party
  - `PATCH /interviews/{id}/complete` — recruiter marks done
  - `PATCH /interviews/{id}/feedback` — add feedback (only after COMPLETED)
  - `GET /interviews/candidate/me`, `GET /interviews/recruiter/me`
  - `GET /interviews/admin/all`, `GET /interviews/status/{status}`, `GET /interviews/range`
- **RabbitMQ:** PRODUCER — publishes to `notification.exchange` with routing keys: `interview.scheduled`, `interview.confirmed`, `interview.rescheduled`, `interview.cancelled`, `interview.completed`, `interview.feedback.updated`
- **REST Client:** `ApplicationServiceClient` (Feign) — fetches application summary, updates application status to INTERVIEW_SCHEDULED
- **Dependencies:** PostgreSQL, RabbitMQ, application-service (Feign), Eureka

### 2.8 Notification Service
- **Port:** 8086
- **Responsibility:** In-app notifications, email delivery, RabbitMQ event consumption, direct messaging
- **Database:** PostgreSQL (JPA ddl-auto)
- **Entities:**
  - `Notification` (notifications) — notificationId (UUID), userId, type, channel, status, title, message, sentAt, readAt, recipientAddress, deliveryAttempts, failureReason, createdAt, updatedAt
  - `Message` (messages) — id (Long), senderId (UUID), receiverId (UUID), applicationId (Long), content, isRead, createdAt
- **Enums:** `NotificationType` (APPLICATION_SUBMITTED, APPLICATION_STATUS_UPDATED, APPLICATION_WITHDRAWN, INTERVIEW_SCHEDULED/CONFIRMED/RESCHEDULED/CANCELLED/COMPLETED/STATUS_UPDATED, SYSTEM_ALERT), `NotificationChannel` (IN_APP, EMAIL), `NotificationStatus` (PENDING, DELIVERED, FAILED, SKIPPED)
- **Key APIs — Notifications:**
  - `GET /notifications/me` — own notifications
  - `GET /notifications/me/unread-count`
  - `PATCH /notifications/{id}/read`, `PATCH /notifications/read-all`
  - `DELETE /notifications/{id}`
  - `POST /notifications` — admin create (IN_APP only)
  - `POST /notifications/email` — send email
  - `POST /notifications/{id}/retry` — admin retry
  - `PATCH /notifications/{id}/status` — admin update status
- **Key APIs — Messaging:**
  - `POST /notifications/messages` — send message (CANDIDATE/RECRUITER)
  - `GET /notifications/messages/me` — own messages
  - `GET /notifications/messages/conversation/{userId}`
  - `PATCH /notifications/messages/{id}/read`
- **RabbitMQ:** CONSUMER — listens on 3 queues:
  - `application.notification.queue` — application events
  - `interview.notification.queue` — interview events (wildcard `interview.#`)
  - `job-notification-queue` — job events (plain string)
- **Email:** Optional Gmail SMTP via `JavaMailSender`, controlled by `app.notifications.mail.enabled`
- **REST Client:** `ProfileServiceClient` — enriches messages with sender/receiver display names
- **Dependencies:** PostgreSQL, RabbitMQ, Gmail SMTP (optional), profile-service (REST), Eureka

### 2.9 Subscription Service
- **Port:** 8087
- **Responsibility:** Recruiter subscription plans, invoicing, plan limits
- **Database:** PostgreSQL (JPA ddl-auto)
- **Entities:**
  - `Subscription` (subscriptions) — subscriptionId (Integer, auto), recruiterId (UUID), plan, startDate, endDate, status, amountPaid
  - `Invoice` (invoices) — invoiceId (Integer, auto), subscriptionId, recruiterId, plan, amount, paymentDate, paymentMode, paymentStatus, transactionId (unique), currency
- **Enums:** `SubscriptionPlan` (FREE, PROFESSIONAL, ENTERPRISE), `SubscriptionStatus` (ACTIVE, CANCELLED, EXPIRED), `PaymentMode`, `PaymentStatus`
- **Key APIs:**
  - `GET /subscriptions/plans` — list plans (public)
  - `POST /subscriptions` — subscribe
  - `GET /subscriptions/me` — current subscription
  - `GET /subscriptions/me/history`
  - `PATCH /subscriptions/{id}/plan` — change plan
  - `PATCH /subscriptions/{id}/cancel`
  - `PATCH /subscriptions/{id}/renew`
  - `GET /subscriptions/recruiter/{id}/limits` — internal: returns job posting limits
  - `GET /invoices/me`, `GET /invoices`, `GET /invoices/{id}`
- **Dependencies:** PostgreSQL, Eureka

### 2.10 Analytics Service
- **Port:** 8088
- **Responsibility:** Recruiter dashboards, per-job metrics, platform-wide admin analytics
- **Database:** NONE (stateless aggregator)
- **Key APIs:**
  - `GET /analytics/recruiter/me` — recruiter summary
  - `GET /analytics/recruiter/me/jobs` — per-job analytics list
  - `GET /analytics/jobs/{jobId}` — single job analytics
  - `GET /analytics/admin` — platform-wide summary
  - All support `from`/`to` date range filters
- **REST Clients:** `JobServiceClient` (fetch jobs), `ApplicationServiceClient` (fetch applications)
- **Computed Metrics:** totalJobs, openJobs, closedJobs, pausedJobs, totalApplications, per-status counts, avgTimeToHireDays, viewToApplyRatio, topJobCategories
- **Dependencies:** job-service (REST), application-service (REST), Eureka

---

## SECTION 3 — KEY BACKEND FLOWS

### 3.1 Registration Flow
```
Client → POST /api/v1/auth/register → Gateway → auth-service
  → Validate email uniqueness → BCrypt password → Save UserCredential to auth_schema.user_credentials
  → Publish UserCreatedEvent to RabbitMQ (user.created.exchange / user.created routing key)
  → Generate JWT access_token + refresh_token → Set HttpOnly cookies → Return AuthResponse
  
RabbitMQ → profile-service UserCreatedConsumer (currently logs only; profile requires explicit POST /profiles)
```

### 3.2 Login/JWT Flow
```
Client → POST /api/v1/auth/login → Gateway (permitAll) → auth-service
  → Verify email exists → BCrypt.matches(password) → Update lastLoginAt
  → Generate JWT (claims: sub=email, userId, role, iat, exp) + RefreshToken
  → Set cookies (access_token, refresh_token) with SameSite/Secure based on COOKIE_SECURE env
  → Return {token, refreshToken, userId, role, email}
```

### 3.3 GitHub OAuth Flow
```
Client → GET /oauth2/authorization/github → Gateway → auth-service
  → Redirect to GitHub → User authorizes → GitHub callback → auth-service exchanges code
  → Create/update UserCredential (provider=GITHUB) → Issue JWT → Redirect to FRONTEND_URL/auth/callback
```

### 3.4 Job Posting Flow (with Subscription Check)
```
Client → POST /api/v1/jobs → Gateway → JWT filter validates → job-service
  → Extract recruiterId from JWT → REST call to subscription-service: GET /subscriptions/recruiter/{id}/limits
  → Check currentJobCount < maxJobsAllowed for plan → If within limit: save Job → Publish to job-notification-queue
  → Return JobResponse
```

### 3.5 Candidate Apply Flow
```
Client → POST /api/v1/applications → Gateway → application-service
  → Validate CANDIDATE role → Check no duplicate (jobId + candidateId unique constraint)
  → REST call to job-service: GET /jobs/{jobId}/recruiter-id → get recruiterId
  → Resolve resumeUrl: request body > REST call to profile-service getCandidateResumeUrl
  → Save Application (status=APPLIED) → Publish to notification.exchange (key: application.submitted)
  → Return ApplicationResponse

RabbitMQ → notification-service NotificationConsumer.consumeApplicationEvent()
  → Creates IN_APP notification for recruiterId: "New Application Submitted"
```

### 3.6 Interview Scheduling Flow
```
Client → POST /api/v1/interviews → Gateway → interview-service
  → Validate RECRUITER role → Feign call to application-service: GET /applications/{id}
  → Validate application status is SHORTLISTED/INTERVIEW_SCHEDULED
  → Check no existing active interview for same application
  → Check recruiter slot availability (no time conflict)
  → Save Interview (status=SCHEDULED)
  → Feign call to application-service: PATCH /applications/{id}/status → INTERVIEW_SCHEDULED
  → Publish to notification.exchange (key: interview.scheduled)
  → Return InterviewResponse

RabbitMQ → notification-service → Creates notification for candidateId: "Interview Scheduled"
```

### 3.7 Analytics Aggregation Flow
```
Client → GET /api/v1/analytics/recruiter/me → Gateway → analytics-service
  → REST call to job-service: GET /jobs/recruiter/{recruiterId} → get all recruiter jobs
  → For each job: REST call to application-service: GET /applications/job/{jobId}
  → Filter by date range → Compute: status counts, avgTimeToHire, viewToApplyRatio, topCategories
  → Return AnalyticsSummary (no data persisted)
```

### 3.8 Notification Event Processing
```
Application/Interview/Job service → Publish event to RabbitMQ
  → notification-service consumer receives event
  → Extracts candidateId/recruiterId from payload
  → Creates Notification entity (channel=IN_APP, status=DELIVERED)
  → Saves to notifications table
  → Client polls GET /notifications/me to see notifications
```

---

## SECTION 4 — INTER-SERVICE COMMUNICATION MAP

### REST (Synchronous) Calls

| Caller | Callee | Endpoint | Purpose | Criticality |
|--------|--------|----------|---------|-------------|
| application-service | job-service | `GET /jobs/{id}/recruiter-id` | Get recruiter UUID for new applications | HIGH — blocks apply |
| application-service | profile-service | `GET /profiles/candidates/{id}/resume-url` | Auto-fill resume URL | MEDIUM — fallback to request body |
| interview-service | application-service | `GET /applications/{id}` | Validate application for interview scheduling | HIGH — blocks scheduling |
| interview-service | application-service | `PATCH /applications/{id}/status` | Update status to INTERVIEW_SCHEDULED | HIGH — state sync |
| job-service | subscription-service | `GET /subscriptions/recruiter/{id}/limits` | Check job posting limits | HIGH — blocks job creation |
| analytics-service | job-service | `GET /jobs/recruiter/{id}` + `GET /jobs` | Fetch jobs for analytics | MEDIUM — read-only |
| analytics-service | application-service | `GET /applications/job/{id}` + `GET /applications` | Fetch applications for metrics | MEDIUM — read-only |
| notification-service | profile-service | `GET /profiles/{userId}` | Enrich message sender/receiver names | LOW — display only |

### RabbitMQ (Async) Events

| Producer | Exchange | Routing Key | Queue | Consumer |
|----------|----------|-------------|-------|----------|
| auth-service | user.created.exchange (Direct) | user.created | user.created.queue | profile-service |
| application-service | notification.exchange (Topic) | application.submitted | application.notification.queue | notification-service |
| application-service | notification.exchange (Topic) | application.status.updated | application.notification.queue | notification-service |
| application-service | notification.exchange (Topic) | application.withdrawn | application.notification.queue | notification-service |
| interview-service | notification.exchange (Topic) | interview.scheduled | interview.notification.queue | notification-service |
| interview-service | notification.exchange (Topic) | interview.confirmed | interview.notification.queue | notification-service |
| interview-service | notification.exchange (Topic) | interview.rescheduled | interview.notification.queue | notification-service |
| interview-service | notification.exchange (Topic) | interview.cancelled | interview.notification.queue | notification-service |
| interview-service | notification.exchange (Topic) | interview.completed | interview.notification.queue | notification-service |
| interview-service | notification.exchange (Topic) | interview.feedback.updated | interview.notification.queue | notification-service |
| job-service | (none — direct queue) | (none) | job-notification-queue | notification-service |

### Circular Dependency Risk
- **interview-service ↔ application-service**: interview-service calls application-service to fetch/update applications. No reverse dependency. **No circular risk.**
- **analytics-service → job-service + application-service**: One-way read-only. **No circular risk.**

### Failure Impact
- **PostgreSQL down** → ALL services fail (except analytics-service)
- **RabbitMQ down** → Registration still works but events fail silently (try-catch wraps all publishes). Notifications won't be created.
- **job-service down** → application-service can't submit apps, analytics-service returns errors
- **application-service down** → interview-service can't schedule, analytics-service returns errors
- **subscription-service down** → job-service can't create jobs

---

## SECTION 5 — DATABASE ARCHITECTURE

### Strategy
- **Single PostgreSQL instance** (`hireconnect_db`) shared across all services
- **Logical isolation** — no cross-service foreign keys, each service owns its tables
- **auth-service** uses `auth_schema` namespace with Flyway migration `V1__init_auth_schema.sql`
- **All other services** use JPA `ddl-auto: update` (Docker profile) or `validate` (default)
- **init.sql** only creates `auth_schema`; other tables auto-created by Hibernate

### Per-Service Tables

| Service | Tables | PK Type | Key Fields |
|---------|--------|---------|------------|
| auth-service | `auth_schema.user_credentials`, `auth_schema.refresh_tokens` | UUID | email (unique), password, role, provider, active |
| profile-service | `candidate_profiles`, `recruiter_profiles`, `candidate_profile_skills`, `candidate_profiles_addresses`, `saved_jobs` | UUID (generated) | userId (unique), fullName, email (unique), mobile (unique), resumeUrl |
| job-service | `jobs`, `job_skills` | Long (auto-increment) | title, category, type, postedBy (UUID ref), status, viewCount |
| application-service | `applications` | UUID | jobId + candidateId (unique), recruiterId, status, resumeUrl |
| interview-service | `interviews` | UUID | applicationId, candidateId, recruiterId, scheduledAt, status, mode |
| notification-service | `notifications`, `messages` | UUID / Long | userId, type, channel, status, deliveryAttempts |
| subscription-service | `subscriptions`, `invoices` | Integer (auto) | recruiterId, plan, status, transactionId (unique) |

### Security-Sensitive Data
- `user_credentials.password` — BCrypt hashed, excluded from `@ToString`
- `user_credentials.email` — PII
- `candidate_profiles.mobile` — PII with Indian format validation
- `refresh_tokens.token` — long-lived credential

### Missing Audit Fields
- `Job` entity has no `updatedAt` field despite being mutable

---

## SECTION 6 — SECURITY ARCHITECTURE

### JWT Flow
1. auth-service generates JWT with claims: `sub` (email), `userId` (UUID), `role`, `iat`, `exp`
2. Signed with HMAC-SHA using `JWT_SECRET` environment variable
3. Default expiration: 3600000ms (1 hour)
4. Gateway `JwtAuthenticationFilter` validates signature + expiration, extracts email + role
5. Gateway creates `UsernamePasswordAuthenticationToken` with `ROLE_` prefix
6. Gateway mutates request — injects/normalizes `Authorization: Bearer` header for downstream
7. Each downstream service has its own `JwtService` + `SecurityConfig` for independent validation

### Public vs Protected Endpoints (Gateway Level)
**Public (permitAll):**
- `/api/v1/auth/**`, `/oauth2/**`, `/login/**`
- `/actuator/health`
- `/uploads/**`, `/api/v1/profiles/resumes/**`
- `GET /api/v1/jobs/**`
- `OPTIONS /**`

**Protected (authenticated):**
- Everything else

### Role-Based Access (Service Level)
| Role | Access Pattern |
|------|---------------|
| CANDIDATE | Own profile/applications/interviews, messaging, saved jobs |
| RECRUITER | Own jobs/applications/interviews, subscriptions, analytics, messaging |
| ADMIN | Full platform access — all entities + user management + notification admin |

### Ownership Validation
Every service implements `assertOwnCandidate()`, `assertOwnRecruiter()`, `assertCanAccess()` methods checking `currentUser.userId().equals(entity.getCandidateId()/getRecruiterId())`.

### Vulnerabilities Found
1. Resume endpoint `/api/v1/profiles/resumes/{userId}/{filename}` is `permitAll` — no auth required
2. No path traversal sanitization on resume `userId`/`filename` parameters
3. No file upload validation (type, size, content)
4. No rate limiting on any endpoint
5. CSRF disabled globally
6. JWT_SECRET in `.env` (not tracked in git, but `.env.example` exists)
7. Redis runs without authentication
## SECTION 7 — RABBITMQ EVENT ARCHITECTURE

### Exchanges

| Exchange Name | Type | Durable | Declaring Service |
|---------------|------|---------|-------------------|
| `user.created.exchange` | DirectExchange | Yes | auth-service |
| `notification.exchange` | TopicExchange | Yes | notification-service, application-service, interview-service |
| _(none — direct queue)_ | — | — | job-service uses queue-only pattern |

### Queues

| Queue Name | Durable | Bound To | Routing Keys |
|------------|---------|----------|--------------|
| `user.created.queue` | Yes | user.created.exchange | `user.created` |
| `application.notification.queue` | Yes | notification.exchange | `application.submitted`, `application.status.updated`, `application.withdrawn` |
| `interview.notification.queue` | Yes | notification.exchange | `interview.#` (wildcard) |
| `job-notification-queue` | Yes | _(none — direct send)_ | _(none)_ |

### Event Payloads

**UserCreatedEvent** (auth → profile):
```json
{ "userId": "UUID", "email": "string", "role": "CANDIDATE|RECRUITER|ADMIN", "fullName": "string" }
```

**ApplicationNotificationEvent** (application → notification):
```json
{ "applicationId": "UUID", "jobId": "Long", "candidateId": "UUID", "recruiterId": "UUID", "status": "APPLIED|...", "timestamp": "datetime", "message": "string" }
```

**InterviewNotificationEvent** (interview → notification):
```json
{ "interviewId": "UUID", "applicationId": "UUID", "candidateId": "UUID", "recruiterId": "UUID", "scheduledAt": "datetime", "status": "SCHEDULED|...", "message": "string", "eventType": "INTERVIEW_SCHEDULED|...", "timestamp": "datetime" }
```

**Job Event** (job → notification): Plain `String` message — e.g., `"Job created with ID: 42"` or `"Job 42 status changed to CLOSED"`

### Failure Handling
- All RabbitMQ publish calls are wrapped in try-catch blocks — failures are logged as warnings, never block the main operation
- No Dead Letter Queues configured
- No retry policies configured
- notification-service consumer methods are `@Transactional` — failed processing rolls back notification creation

---

## SECTION 8 — REDIS & ELASTICSEARCH ARCHITECTURE

### Redis (Profile Service)
- **Purpose:** Caching profile lookups
- **Configuration:** Configured in `application-docker.yml` with `REDIS_HOST` env variable
- **Port:** 6379 (no authentication)
- **Pattern:** Spring Data Redis / `@Cacheable` annotations
- **No Redis usage in any other service**

### Elasticsearch (Job Service)
- **Purpose:** Full-text job search indexing and fuzzy search
- **Version:** 8.15.3
- **Configuration:** Single-node, xpack.security disabled
- **Port:** 9200
- **Reindexing:** Controlled via `APP_SEARCH_REINDEX_ON_STARTUP` env variable
- **Docker:** No health check configured (identified as a gap)
- **Search Flow:**
  ```
  POST /api/v1/jobs (create) → Save to PostgreSQL → Index to Elasticsearch
  GET /api/v1/jobs?title=...&category=... → Query Elasticsearch → Return paginated results
  ```

### Missing Opportunities
- No Redis caching for job-service (high-read endpoint)
- No Redis caching for subscription limits (called on every job creation)
- No token blacklisting in Redis (logout doesn't invalidate JWT)
- No distributed session/rate limiting via Redis

---

## SECTION 9 — API GATEWAY ARCHITECTURE

### Technology
Spring Cloud Gateway MVC (servlet-based, not reactive WebFlux)

### JWT Filter Behavior (`JwtAuthenticationFilter`)
1. Extends `OncePerRequestFilter`
2. `shouldNotFilter()` skips: `/api/v1/auth/**`, `/oauth2/**`, `/login/**`, `/actuator/health`, `/error`, `GET /api/v1/jobs**`
3. Token extraction: `Authorization: Bearer` header first, then `access_token` cookie fallback
4. Missing token → 401 immediately
5. Invalid/expired token → 401 immediately
6. Valid token → Extract email + role → Create `UsernamePasswordAuthenticationToken` with `ROLE_` prefix
7. Mutates request via `HttpServletRequestWrapper` — ensures downstream always sees `Authorization: Bearer` header

### CORS Configuration
- Reads `app.cors.allowed-origin-patterns` from env (comma-separated)
- Uses `setAllowedOriginPatterns()` (supports wildcards like `http://localhost:*`)
- Allowed methods: GET, POST, PUT, PATCH, DELETE, OPTIONS
- Allowed headers: Authorization, Content-Type
- Exposed headers: Authorization
- Credentials: true

### Gateway Risks
1. `/uploads/**` and `/api/v1/profiles/resumes/**` are `permitAll` — unauthenticated file access
2. `shouldNotFilter()` in JwtFilter doesn't skip `/uploads/**` or `/api/v1/profiles/resumes/**` — filter runs but SecurityConfig permits anyway
3. No rate limiting
4. No circuit breaker for downstream service failures
5. No request/response logging

---

## SECTION 10 — DEPLOYMENT & DEVOPS ARCHITECTURE

### Docker Compose
- **Infrastructure:** postgres:15, rabbitmq:3-management, redis:7, elasticsearch:8.15.3
- **Services:** 10 containers (discovery-server, api-gateway, auth-service, profile-service, job-service, application-service, interview-service, notification-service, subscription-service, analytics-service)
- **Ghost service:** `hireconnect-web` block exists in docker-compose.yml but `./hireconnect-web` directory doesn't exist — build fails

### Container Dependency Chain
```
postgres + rabbitmq + redis + elasticsearch (infrastructure)
  └── discovery-server
        └── api-gateway ──────────────────────────────────────┐
        └── auth-service (depends: postgres, rabbitmq)        │
        └── profile-service (depends: postgres, redis, rabbit)│
        └── job-service (depends: postgres, elasticsearch)    │
              └── application-service (depends: job healthy)  │
                    └── interview-service (depends: app healthy)
        └── notification-service (depends: postgres, rabbit)  │
        └── subscription-service (depends: postgres)          │
        └── analytics-service (depends: job, app healthy)     │
        └── [hireconnect-web] ← GHOST — WILL FAIL            │
```

### Health Checks
All services except elasticsearch expose: `curl -fsS http://localhost:{port}/actuator/health/readiness`
**Elasticsearch has NO health check** — services depending on it may start before it's ready.

### Environment Strategy
- `.env` file in project root — read by docker-compose via `${VAR}` syntax
- `.env.example` — template with placeholders
- `.gitignore` correctly excludes `.env` and `.env.*` except `.env.example`
- Each service has: `application.yml` (base), `application-local.yml` (IDE dev), `application-docker.yml` (containers)
- `SPRING_PROFILES_ACTIVE: docker` set for all containers

### SonarQube
- `sonar-project.properties` exists at project root
- Configures all 10 service source/test/binary paths
- JaCoCo XML report paths configured per service
- SonarQube is NOT in docker-compose — requires external setup

### GitHub Actions
- `.github/java-upgrade/hooks/` directory exists but contains only a `.gitignore` (6 bytes)
- No CI/CD workflows found

### Monitoring Gaps
- No distributed tracing (no Zipkin/Jaeger)
- No centralized logging (no ELK/Loki)
- No metrics export (no Prometheus/Micrometer)
- No alerting
- Only `/actuator/health` and `/actuator/info` exposed

---

## SECTION 11 — COMPLETE COMPONENT RELATIONSHIP MAP

```
Angular Frontend (:4200)
  → API Gateway (:8080)
      ├── [JWT Filter: validates token, mutates Authorization header]
      ├── [CORS: allowedOriginPatterns, credentials=true]
      │
      ├── Auth Service (:8081)
      │   ├── → PostgreSQL (:5432) [auth_schema — Flyway]
      │   │       Tables: user_credentials, refresh_tokens
      │   ├── → RabbitMQ (:5672) [PRODUCES: user.created.exchange → user.created]
      │   └── → Eureka (:8761)
      │
      ├── Profile Service (:8082)
      │   ├── → PostgreSQL (:5432) [ddl-auto]
      │   │       Tables: candidate_profiles, recruiter_profiles, saved_jobs, candidate_profile_skills, candidate_profiles_addresses
      │   ├── → Redis (:6379) [profile caching]
      │   ├── → RabbitMQ (:5672) [CONSUMES: user.created.queue — logs only]
      │   ├── → File System [resume upload/serve via Docker volume]
      │   ├── REST → Job Service [saved job details]
      │   └── → Eureka (:8761)
      │
      ├── Job Service (:8083)
      │   ├── → PostgreSQL (:5432) [ddl-auto]
      │   │       Tables: jobs, job_skills
      │   ├── → Elasticsearch (:9200) [job indexing + search]
      │   ├── → RabbitMQ (:5672) [PRODUCES: job-notification-queue — plain string]
      │   ├── REST → Subscription Service [check posting limits]
      │   └── → Eureka (:8761)
      │
      ├── Application Service (:8084)
      │   ├── → PostgreSQL (:5432) [ddl-auto]
      │   │       Tables: applications
      │   ├── → RabbitMQ (:5672) [PRODUCES: notification.exchange → application.*]
      │   ├── REST → Job Service [get recruiter ID]
      │   ├── REST → Profile Service [get candidate resume URL]
      │   └── → Eureka (:8761)
      │
      ├── Interview Service (:8085)
      │   ├── → PostgreSQL (:5432) [ddl-auto]
      │   │       Tables: interviews
      │   ├── → RabbitMQ (:5672) [PRODUCES: notification.exchange → interview.*]
      │   ├── Feign → Application Service [get/update application]
      │   └── → Eureka (:8761)
      │
      ├── Notification Service (:8086)
      │   ├── → PostgreSQL (:5432) [ddl-auto]
      │   │       Tables: notifications, messages
      │   ├── → RabbitMQ (:5672) [CONSUMES: application.notification.queue, interview.notification.queue, job-notification-queue]
      │   ├── → Gmail SMTP [optional email delivery]
      │   ├── REST → Profile Service [message sender/receiver names]
      │   └── → Eureka (:8761)
      │
      ├── Subscription Service (:8087)
      │   ├── → PostgreSQL (:5432) [ddl-auto]
      │   │       Tables: subscriptions, invoices
      │   └── → Eureka (:8761)
      │
      └── Analytics Service (:8088) [STATELESS — no database]
          ├── REST → Job Service [fetch jobs data]
          ├── REST → Application Service [fetch application data]
          └── → Eureka (:8761)
```

---

## SECTION 12 — DIAGRAM GENERATION DATASET

### Recommended Diagram Types

#### 1. High-Level System Architecture (Mermaid Flowchart LR)
```mermaid
flowchart LR
    subgraph Client["Client Layer"]
        FE["Angular Frontend :4200"]
    end

    subgraph Gateway["Gateway Layer"]
        GW["API Gateway :8080"]
    end

    subgraph Services["Service Layer"]
        AUTH["Auth Service :8081"]
        PROF["Profile Service :8082"]
        JOB["Job Service :8083"]
        APP["Application Service :8084"]
        INT["Interview Service :8085"]
        NOTIF["Notification Service :8086"]
        SUB["Subscription Service :8087"]
        ANA["Analytics Service :8088"]
    end

    subgraph Discovery["Discovery Layer"]
        EUR["Eureka Server :8761"]
    end

    subgraph Messaging["Messaging Layer"]
        RMQ["RabbitMQ :5672"]
    end

    subgraph Data["Data Layer"]
        PG[("PostgreSQL :5432")]
        RD[("Redis :6379")]
        ES[("Elasticsearch :9200")]
    end

    subgraph External["External"]
        SMTP["Gmail SMTP"]
    end

    FE --> GW
    GW --> AUTH & PROF & JOB & APP & INT & NOTIF & SUB & ANA

    AUTH & PROF & JOB & APP & INT & NOTIF & SUB --> PG
    PROF --> RD
    JOB --> ES

    AUTH -->|"user.created"| RMQ
    APP -->|"application.*"| RMQ
    INT -->|"interview.*"| RMQ
    JOB -->|"job events"| RMQ
    RMQ -->|"consumes"| NOTIF
    RMQ -->|"user.created"| PROF

    NOTIF --> SMTP
    APP -->|"REST"| JOB
    APP -->|"REST"| PROF
    INT -->|"Feign"| APP
    JOB -->|"REST"| SUB
    ANA -->|"REST"| JOB
    ANA -->|"REST"| APP
    NOTIF -->|"REST"| PROF

    AUTH & PROF & JOB & APP & INT & NOTIF & SUB & ANA & GW --> EUR
```

#### 2. Authentication Flow (Sequence Diagram)
```mermaid
sequenceDiagram
    participant C as Client
    participant GW as API Gateway
    participant AS as Auth Service
    participant DB as PostgreSQL
    participant MQ as RabbitMQ
    participant PS as Profile Service

    C->>GW: POST /api/v1/auth/register
    GW->>AS: Forward (permitAll)
    AS->>DB: Save UserCredential
    AS->>MQ: Publish UserCreatedEvent
    MQ->>PS: Consume (logs only)
    AS-->>GW: AuthResponse + Set-Cookie
    GW-->>C: 200 + cookies

    C->>GW: POST /api/v1/auth/login
    GW->>AS: Forward (permitAll)
    AS->>DB: Verify credentials
    AS-->>GW: JWT + cookies
    GW-->>C: 200 + cookies

    C->>GW: GET /api/v1/profiles/me
    GW->>GW: JwtFilter validates token
    GW->>PS: Forward with Authorization header
    PS-->>GW: Profile data
    GW-->>C: 200 Profile
```

#### 3. RabbitMQ Event Flow
```mermaid
flowchart TD
    subgraph Producers
        AUTH["Auth Service"]
        APP["Application Service"]
        INT["Interview Service"]
        JOB["Job Service"]
    end

    subgraph Exchanges
        UCE["user.created.exchange\n(Direct)"]
        NE["notification.exchange\n(Topic)"]
    end

    subgraph Queues
        UCQ["user.created.queue"]
        ANQ["application.notification.queue"]
        INQ["interview.notification.queue"]
        JNQ["job-notification-queue"]
    end

    subgraph Consumers
        PROF["Profile Service"]
        NOTIF["Notification Service"]
    end

    AUTH -->|"user.created"| UCE
    UCE --> UCQ
    UCQ --> PROF

    APP -->|"application.submitted"| NE
    APP -->|"application.status.updated"| NE
    APP -->|"application.withdrawn"| NE
    NE --> ANQ
    ANQ --> NOTIF

    INT -->|"interview.#"| NE
    NE --> INQ
    INQ --> NOTIF

    JOB -->|"direct send"| JNQ
    JNQ --> NOTIF
```

#### 4. Database Schema Overview
```mermaid
erDiagram
    USER_CREDENTIALS {
        UUID id PK
        String email UK
        String password
        UserRole role
        Provider provider
        String mobileNumber
        boolean active
        DateTime createdAt
    }

    REFRESH_TOKENS {
        Long id PK
        UUID userId FK
        String token UK
        DateTime expiryDate
    }

    CANDIDATE_PROFILES {
        UUID profileId PK
        UUID userId UK
        String fullName
        String email UK
        String mobile UK
        String resumeUrl
        Integer experience
    }

    JOBS {
        Long jobId PK
        String title
        String category
        UUID postedBy
        JobStatus status
        Long viewCount
    }

    APPLICATIONS {
        UUID applicationId PK
        Long jobId
        UUID candidateId
        UUID recruiterId
        ApplicationStatus status
    }

    INTERVIEWS {
        UUID interviewId PK
        UUID applicationId
        UUID candidateId
        UUID recruiterId
        InterviewStatus status
        DateTime scheduledAt
    }

    SUBSCRIPTIONS {
        Integer subscriptionId PK
        UUID recruiterId
        SubscriptionPlan plan
        SubscriptionStatus status
    }

    NOTIFICATIONS {
        UUID notificationId PK
        UUID userId
        NotificationType type
        NotificationStatus status
    }

    MESSAGES {
        Long id PK
        UUID senderId
        UUID receiverId
        String content
        boolean isRead
    }
```

### Color Grouping Suggestions
| Layer | Color | Components |
|-------|-------|------------|
| Client | Blue (#4A90D9) | Angular Frontend |
| Gateway | Orange (#F5A623) | API Gateway |
| Core Services | Green (#7ED321) | Auth, Profile, Job, Application |
| Support Services | Purple (#9B59B6) | Interview, Notification, Subscription, Analytics |
| Messaging | Yellow (#F8E71C) | RabbitMQ |
| Data | Red (#E74C3C) | PostgreSQL, Redis, Elasticsearch |
| Discovery | Cyan (#00BCD4) | Eureka |
| External | Gray (#95A5A6) | Gmail SMTP, GitHub OAuth |

### Layered Architecture Summary
```
┌─────────────────────────────────────────────────────┐
│                  CLIENT LAYER                        │
│              Angular Frontend :4200                  │
├─────────────────────────────────────────────────────┤
│                  GATEWAY LAYER                       │
│         API Gateway :8080 (JWT + CORS + LB)         │
├─────────────────────────────────────────────────────┤
│                  SERVICE LAYER                       │
│  Auth  Profile  Job  Application  Interview         │
│  Notification  Subscription  Analytics              │
├─────────────────────────────────────────────────────┤
│                  DISCOVERY LAYER                     │
│              Eureka Server :8761                     │
├─────────────────────────────────────────────────────┤
│                  MESSAGING LAYER                     │
│              RabbitMQ :5672                          │
├─────────────────────────────────────────────────────┤
│                  DATA LAYER                          │
│    PostgreSQL :5432  │  Redis :6379  │  ES :9200    │
├─────────────────────────────────────────────────────┤
│                  EXTERNAL LAYER                      │
│         Gmail SMTP  │  GitHub OAuth                  │
└─────────────────────────────────────────────────────┘
```

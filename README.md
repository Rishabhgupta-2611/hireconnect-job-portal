# HireConnect Microservices Backend

<p align="center">
  <strong>An enterprise-grade, distributed Job Portal platform built with Spring Boot 3, Spring Cloud, and Docker.</strong>
</p>

## 📖 Project Overview

HireConnect is a highly scalable job portal ecosystem divided into specialized microservices. It connects **Candidates** looking for jobs with **Recruiters** who can post listings, manage applications, and schedule interviews. An **Admin** layer sits on top to monitor platform health, analytics, and billing.

The system is decoupled using event-driven architectures (RabbitMQ) for notifications and cached metrics (Redis), with a highly optimized search engine (Elasticsearch) for rapid job discovery.

---

## 🏗️ Architecture Diagram

```mermaid
graph TD
    Client[Web / Angular Client] -->|HTTP / REST| Gateway[API Gateway :8080]
    
    subgraph Spring Cloud Infrastructure
        Gateway
        Eureka[Discovery Server :8761]
    end
    
    Gateway -->|Routes via Eureka| Auth[Auth Service]
    Gateway -->|Routes via Eureka| Profile[Profile Service]
    Gateway -->|Routes via Eureka| Job[Job Service]
    Gateway -->|Routes via Eureka| App[Application Service]
    Gateway -->|Routes via Eureka| Interview[Interview Service]
    Gateway -->|Routes via Eureka| Notify[Notification Service]
    Gateway -->|Routes via Eureka| Sub[Subscription Service]
    Gateway -->|Routes via Eureka| Analytics[Analytics Service]

    subgraph Data Layer
        DB[(PostgreSQL)]
        Cache[(Redis)]
        MQ[[RabbitMQ]]
        ES[(Elasticsearch)]
    end

    Auth --> DB
    Profile --> DB
    Profile --> Cache
    Job --> DB
    Job --> ES
    App --> DB
    Interview --> DB
    Sub --> DB
    
    Auth -.->|Events| MQ
    Job -.->|Events| MQ
    MQ -.->|Consumes| Notify
```

---

## 🛠️ Tech Stack

- **Framework**: Spring Boot 3, Java 17
- **Routing & Discovery**: Spring Cloud Gateway, Netflix Eureka
- **Security**: Spring Security, JWT (JSON Web Tokens)
- **Databases**: PostgreSQL (Relational), Elasticsearch (Search)
- **Caching & Messaging**: Redis, RabbitMQ
- **Deployment**: Docker, Docker Compose

---

## 🧩 Microservices Explanation

1. **API Gateway**: Single entry point. Handles JWT validation, CORS, and dynamic routing.
2. **Discovery Server**: Eureka server for dynamic service registration.
3. **Auth Service**: Manages user registration, login, and issues JWTs.
4. **Profile Service**: Manages user/recruiter profiles. Uses Redis for rapid profile lookups.
5. **Job Service**: Manages job postings. Syncs with Elasticsearch for fast searching.
6. **Application Service**: Handles the job application lifecycle (Applied -> Shortlisted -> Hired).
7. **Interview Service**: Scheduling engine for candidate interviews.
8. **Notification Service**: Consumes RabbitMQ events to send email/system alerts.
9. **Subscription Service**: Manages recruiter billing and platform invoices.
10. **Analytics Service**: Aggregates platform data for dashboard metrics.

---

## 🚀 Setup Instructions

### Local Development (Maven)
`application-local.yml` files are intended for local development only. Keep them developer-specific and never use them as a source for production secrets.

1. **Infrastructure**: You must have PostgreSQL, Redis, RabbitMQ, and Elasticsearch running locally. 
2. **Start Discovery**: Boot `discovery-server` first.
3. **Start Services**: Boot `api-gateway` and the rest of the services.
```bash
cd auth-service
mvn spring-boot:run
```

### Docker Compose (Recommended)
You can launch the entire ecosystem (including databases) via Docker.
```bash
# Build all microservice images and start
docker-compose up --build -d

# View logs
docker-compose logs -f api-gateway
```

---

## 🌐 API Gateway & Routing

All traffic must flow through the API Gateway on **Port 8080**.
Base Path: `http://localhost:8080/api/v1/`

**Example Endpoints:**
- `POST /api/v1/auth/login` (Routes to auth-service)
- `GET /api/v1/jobs/search` (Routes to job-service)

### 📚 Swagger / OpenAPI Documentation
Once the services are running, individual API documentation can be accessed directly on the service ports (e.g., `http://localhost:8081/swagger-ui.html` for Auth).

---

## 🔐 Security Note & JWT
Currently, for ease of development, the **Auth Service** returns the JWT inside a standard JSON payload. The Angular frontend stores this in `localStorage`. 

> ⚠️ **Production Recommendation**: To prevent Cross-Site Scripting (XSS) attacks, production deployments should refactor the Auth Service to set the JWT in an `HttpOnly`, `Secure` cookie, ensuring the token is inaccessible to JavaScript.

---

## 🔑 Environment Variables
The root `docker-compose.yml` automatically passes standard environments. Key configurations:
- `JWT_SECRET`: Base64 encoded secret for token signing.
- `POSTGRES_DB` / `USER` / `PASSWORD`: Database credentials.
- `SPRING_RABBITMQ_USERNAME`: Message broker credentials.
- `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE`: Registration URL (`http://discovery-server:8761/eureka/`).
- `FRONTEND_URL`: Set to `http://localhost:4200` for local frontend development.

### Secret Management Rules
- Never commit production secrets (JWT keys, OAuth client secrets, DB passwords, SMTP passwords) to Git.
- Production values must be injected through environment variables or deployment secret managers (Docker secrets, Kubernetes Secrets, CI/CD vaults, cloud secret stores).
- Use `.env.example` as a template only; create your own local `.env` file privately.

### CORS Deployment Note
- CORS origin settings used for local development must be reviewed before deployment.
- Update allowed origins to the exact deployed frontend domain(s) during environment-specific deployment configuration.

---

## ❓ Common Troubleshooting

- **Services failing to register**: Ensure `discovery-server` is fully booted before bringing up secondary services.
- **Elasticsearch Crash (Exit 137)**: Elasticsearch requires sufficient memory. Docker must be allocated at least 4GB of RAM in your Docker Desktop settings.
- **CORS Blocked**: Update `CORS_ALLOWED_ORIGIN_PATTERNS` in the `api-gateway` environment config to explicitly include your frontend domain.

# HireConnect Microservices

HireConnect is a Spring Boot microservices backend centered on service discovery, edge routing, and authentication. This repository currently focuses on three core services:

- `discovery-server`: Eureka registry for service discovery
- `api-gateway`: single entry point with JWT-based route protection
- `auth-service`: user registration, login, token refresh, JWT validation, OAuth2 GitHub login, Flyway migrations, Redis-backed logout blacklist, and RabbitMQ event publishing

Supporting infrastructure for local and Docker runs:

- PostgreSQL
- Redis
- RabbitMQ

The repository also contains an optional `notification-service`, but the core startup and verification flow below is written around the three services above.

## Architecture

```text
Client / Frontend
       |
       v
  api-gateway :8080
       |
       +--> auth-service :8081
               |
               +--> PostgreSQL :5432
               +--> Redis :6379
               +--> RabbitMQ :5672
       |
       v
discovery-server :8761
```

Key runtime flow:

1. `discovery-server` starts first and exposes the Eureka dashboard.
2. `auth-service` and `api-gateway` register themselves with Eureka.
3. `api-gateway` routes `/auth/**`, `/oauth2/**`, and `/login/**` to `auth-service` using `lb://auth-service`.
4. JWT validation happens at the gateway for protected routes and inside `auth-service` for auth-related token operations.

## Prerequisites

- Java 21
- Maven 3.9+ or the included Maven wrappers
- Docker Desktop / Docker Engine with Docker Compose support
- Git

## Environment Variables

Create a root `.env` from `.env.example` before running Docker.

```bash
cp .env.example .env
```

Required variables:

| Variable | Purpose |
| --- | --- |
| `POSTGRES_DB` | PostgreSQL database name |
| `POSTGRES_USER` | PostgreSQL username |
| `POSTGRES_PASSWORD` | PostgreSQL password |
| `SPRING_DATASOURCE_USERNAME` | JDBC username for services |
| `SPRING_DATASOURCE_PASSWORD` | JDBC password for services |
| `SPRING_RABBITMQ_USERNAME` | RabbitMQ username |
| `SPRING_RABBITMQ_PASSWORD` | RabbitMQ password |
| `JWT_SECRET` | Shared JWT signing secret used by `auth-service` and `api-gateway` |
| `JWT_EXPIRATION` | Access-token lifetime in milliseconds |
| `GITHUB_CLIENT_ID` | GitHub OAuth client ID for `auth-service` |
| `GITHUB_CLIENT_SECRET` | GitHub OAuth client secret for `auth-service` |
| `GITHUB_REDIRECT_URI` | OAuth callback URI, typically `http://localhost:8080/login/oauth2/code/github` |
| `FRONTEND_URL` | Frontend base URL used after OAuth login |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | Allowed frontend origins for `auth-service` and `api-gateway` |
| `COOKIE_SECURE` | Whether OAuth cookies should be marked secure |
| `SPRING_MAIL_USERNAME` | Mail username if notification flow is enabled |
| `SPRING_MAIL_PASSWORD` | Mail password if notification flow is enabled |

Notes:

- Do not commit `.env`.
- Keep `JWT_SECRET` identical for both `auth-service` and `api-gateway`.
- `.env.example` contains placeholder values only.

## Local Run

Start infrastructure first:

```powershell
docker compose up -d postgres redis rabbitmq
```

Run the services in this order, each in its own terminal:

```powershell
cd discovery-server
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
cd auth-service
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
cd api-gateway
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

## Docker Run

Bring up the core stack with infrastructure:

```powershell
docker compose up -d --build postgres redis rabbitmq discovery-server auth-service api-gateway
```

Tail logs if needed:

```powershell
docker compose logs -f discovery-server auth-service api-gateway
```

Stop the stack:

```powershell
docker compose down
```

Remove containers and volumes:

```powershell
docker compose down -v
```

## Service Ports

| Component | Port |
| --- | --- |
| API Gateway | `8080` |
| Auth Service | `8081` |
| Discovery Server | `8761` |
| PostgreSQL | `5432` |
| Redis | `6379` |
| RabbitMQ AMQP | `5672` |
| RabbitMQ Management UI | `15672` |

## Eureka Dashboard

Open the Eureka dashboard at:

```text
http://localhost:8761
```

Once everything is healthy, you should see `AUTH-SERVICE` and `API-GATEWAY` registered.

## Sample cURL Auth Flow

Register a user through the gateway:

```bash
curl -i -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "email":"candidate@example.com",
    "password":"StrongPass123",
    "mobile":"9876543210",
    "fullName":"Candidate User",
    "role":"CANDIDATE"
  }'
```

Log in and receive access + refresh tokens:

```bash
curl -i -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email":"candidate@example.com",
    "password":"StrongPass123"
  }'
```

Validate an access token:

```bash
curl -i http://localhost:8080/auth/validate \
  -H "Authorization: Bearer <ACCESS_TOKEN>"
```

Refresh an access token:

```bash
curl -i -X POST http://localhost:8080/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken":"<REFRESH_TOKEN>"
  }'
```

Check that protected routes reject missing tokens:

```bash
curl -i http://localhost:8080/notifications
```

Expected result: `401 Unauthorized` from the gateway security layer when no bearer token is supplied.

## Build Verification

Useful verification commands:

```powershell
cd auth-service
mvn test
```

```powershell
cd api-gateway
mvn test
```

```powershell
cd discovery-server
mvn test
```

## GitHub Readiness Checklist

- `.env` is ignored
- `.env.example` contains placeholders only
- Docker build contexts exclude `.env` and `target/`
- `auth-service`, `docker-compose.yml`, `docker/postgres/init.sql`, and gateway security classes must be committed before push
- Review `git status` before pushing to confirm only intended project files are staged

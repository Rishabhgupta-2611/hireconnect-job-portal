# HireConnect

HireConnect is a microservices-based job portal backend built with Spring Boot and Spring Cloud. The current implementation includes service discovery, centralized routing, authentication, profile management, job management, application lifecycle management, interview scheduling, notification history, and recruiter subscription management for candidates and recruiters.

## Overview

The project is currently implemented across these nine services:

- `discovery-server`
- `api-gateway`
- `auth-service`
- `profile-service`
- `job-service`
- `application-service`
- `interview-service`
- `notification-service`
- `subscription-service`

Supporting infrastructure used by the current stack:

- PostgreSQL
- Redis
- RabbitMQ
- Elasticsearch
- Docker Compose

## Current Implemented Services

- `discovery-server`: Eureka service registry used for service discovery.
- `api-gateway`: single entry point for client requests with route forwarding and JWT-aware gateway security.
- `auth-service`: user registration, login, JWT token issuance, refresh token flow, token validation, and GitHub OAuth login.
- `profile-service`: candidate and recruiter profile management with secured CRUD APIs, resume upload support, and Swagger documentation.
- `job-service`: recruiter-owned job posting CRUD, public job retrieval, search/filter APIs, Swagger documentation, and Elasticsearch-backed search indexing support.
- `application-service`: candidate application submission, duplicate prevention, ownership-aware reads, recruiter/admin status transitions, and withdrawal APIs.
- `interview-service`: recruiter-owned interview scheduling, candidate confirmation, ownership-aware interview access, rescheduling, lifecycle status updates, and feedback APIs.
- `notification-service`: user-facing notification history, ownership-safe reads, optional email delivery endpoint, and RabbitMQ consumers for application/interview alerts.
- `subscription-service`: recruiter subscription lifecycle management with tier selection, renew/cancel/change-plan operations, invoice history, JWT ownership checks, and Swagger documentation.

## Architecture / Service Flow

```text
Client / Frontend
       |
       v
  api-gateway :8080
       |
       +--> auth-service :8081
       |
       +--> profile-service :8082
       |
       +--> job-service :8083
       |
       +--> application-service :8084
       |
       +--> interview-service :8085
       |
       +--> notification-service :8086
       |
       +--> subscription-service :8087
       |
       v
discovery-server :8761

Shared Infrastructure
  - PostgreSQL :5432
  - Redis :6379
  - RabbitMQ :5672
  - Elasticsearch :9200
```

Current interaction flow:

1. `discovery-server` starts first and acts as the Eureka registry.
2. `auth-service`, `profile-service`, `job-service`, `application-service`, `interview-service`, `notification-service`, `subscription-service`, and `api-gateway` register with Eureka.
3. `api-gateway` routes client traffic to internal services using service discovery.
4. `auth-service` handles identity, login, refresh tokens, and OAuth callbacks.
5. `profile-service` exposes secured candidate and recruiter profile APIs.
6. `job-service` exposes recruiter-owned job creation, update, deletion, and public search/filter APIs.
7. `application-service` manages `/applications/**` APIs for submission, self-service access, recruiter review, status updates, and withdrawal.
8. `interview-service` manages `/interviews/**` APIs for scheduling, ownership-safe retrieval, confirmation, rescheduling, status transitions, and feedback.
9. `notification-service` manages `/notifications/**` APIs for notification history, read-state tracking, admin-created alerts, and event-driven alert ingestion.
10. `subscription-service` manages `/subscriptions/**` and `/invoices/**` APIs for recruiter plan selection, upgrade/downgrade, renew/cancel actions, and invoice history.
11. JWT-based authentication is used across secured APIs so services can work behind the gateway cleanly.

## Tech Stack

- Java 21
- Spring Boot
- Spring Cloud Gateway
- Eureka Server
- Spring Security
- JWT
- PostgreSQL
- Redis
- RabbitMQ
- Elasticsearch
- Docker / Docker Compose
- Swagger / OpenAPI
- Maven

## Project Structure

```text
HireConnect/
|-- discovery-server/
|-- api-gateway/
|-- auth-service/
|-- profile-service/
|-- job-service/
|-- application-service/
|-- interview-service/
|-- notification-service/
|-- subscription-service/
|-- docker-compose.yml
|-- .env.example
`-- README.md
```

## Completed Features

- Service discovery using Eureka
- Central API routing through API Gateway
- User registration and login
- JWT authentication and refresh token flow
- GitHub OAuth login support in `auth-service`
- Candidate and recruiter profile management
- Job posting CRUD and recruiter ownership enforcement
- Application submission, lifecycle tracking, withdrawal, and duplicate application prevention
- Interview scheduling, ownership-safe retrieval, confirmation, rescheduling, recruiter feedback, and lifecycle tracking
- Notification history with read-state tracking, admin-created alerts, retryable delivery state, and event-driven interview/application alert consumption
- Recruiter subscription lifecycle management with Free, Professional, and Enterprise plans plus invoice history
- Job search and filtering by title, category, location, salary range, and experience level
- Secured profile CRUD APIs
- Dockerized multi-service startup with Docker Compose
- Swagger / OpenAPI documentation for implemented services

## API / Access URLs

Local URLs for the current implementation:

- Eureka dashboard: `http://localhost:8761`
- API Gateway base URL: `http://localhost:8080`
- Auth service Swagger UI: `http://localhost:8081/swagger-ui.html`
- Auth service OpenAPI docs: `http://localhost:8081/v3/api-docs`
- Profile service Swagger UI: `http://localhost:8082/swagger-ui.html`
- Profile service OpenAPI docs: `http://localhost:8082/v3/api-docs`
- Profile service Actuator health: `http://localhost:8082/actuator/health`
- Job service Swagger UI: `http://localhost:8083/swagger-ui.html`
- Job service OpenAPI docs: `http://localhost:8083/v3/api-docs`
- Job service Actuator health: `http://localhost:8083/actuator/health`
- Application service Swagger UI: `http://localhost:8084/swagger-ui.html`
- Application service OpenAPI docs: `http://localhost:8084/v3/api-docs`
- Application service Actuator health: `http://localhost:8084/actuator/health`
- Interview service Swagger UI: `http://localhost:8085/swagger-ui.html`
- Interview service OpenAPI docs: `http://localhost:8085/v3/api-docs`
- Interview service Actuator health: `http://localhost:8085/actuator/health`
- Notification service Swagger UI: `http://localhost:8086/swagger-ui.html`
- Notification service OpenAPI docs: `http://localhost:8086/v3/api-docs`
- Notification service Actuator health: `http://localhost:8086/actuator/health`
- Subscription service Swagger UI: `http://localhost:8087/swagger-ui.html`
- Subscription service OpenAPI docs: `http://localhost:8087/v3/api-docs`
- Subscription service Actuator health: `http://localhost:8087/actuator/health`

Gateway routes currently available:

- `/auth/**`
- `/oauth2/**`
- `/login/**`
- `/profiles/**`
- `/jobs/**`
- `/applications/**`
- `/interviews/**`
- `/notifications/**`
- `/subscriptions/**`
- `/invoices/**`

## How to Run the Project

### Local Development

Start shared local dependencies first:

```powershell
docker compose up -d postgres redis rabbitmq elasticsearch
```

Local prerequisites for `job-service`:

- PostgreSQL on `localhost:5432`
- RabbitMQ on `localhost:5672`
- Elasticsearch on `localhost:9200`
- `discovery-server` running on `localhost:8761`

Local prerequisites for `application-service`:

- PostgreSQL on `localhost:5432`
- `job-service` running on `localhost:8083`
- `discovery-server` running on `localhost:8761`

Local prerequisites for `interview-service`:

- PostgreSQL on `localhost:5432`
- RabbitMQ on `localhost:5672`
- `application-service` running on `localhost:8084`
- `discovery-server` running on `localhost:8761`

Local prerequisites for `notification-service`:

- PostgreSQL on `localhost:5432`
- RabbitMQ on `localhost:5672`
- `discovery-server` running on `localhost:8761`

Local prerequisites for `subscription-service`:

- PostgreSQL on `localhost:5432`
- `discovery-server` running on `localhost:8761`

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
cd profile-service
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
cd job-service
.\mvnw.cmd clean install
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
cd application-service
.\mvnw.cmd clean install
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
cd interview-service
.\mvnw.cmd clean install
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
cd notification-service
.\mvnw.cmd clean install
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
cd subscription-service
.\mvnw.cmd clean install
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
cd api-gateway
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

If you are working on `notification-service` only, the minimum local stack is `postgres`, `rabbitmq`, `discovery-server`, and `notification-service`.

### Docker Setup

Create a root `.env` file from `.env.example`:

```bash
cp .env.example .env
```

Start the current stack:

```powershell
docker compose up -d --build postgres redis rabbitmq elasticsearch discovery-server auth-service profile-service job-service application-service analytics-service interview-service notification-service subscription-service api-gateway
```

View logs if needed:

```powershell
docker compose logs -f discovery-server auth-service profile-service job-service application-service analytics-service interview-service notification-service subscription-service api-gateway
```

Stop the stack:

```powershell
docker compose down
```

## Environment Variables

- Docker Compose uses the root global `.env` file beside `docker-compose.yml`.
- Use `.env.example` as the safe template for required variables.
- Do not commit real secrets to GitHub.
- Service-local `application-local.yml` files are for local development only.
- If a service gitignores its `application-local.yml`, keep it local and do not push it.
- Shared secrets such as `JWT_SECRET` must stay consistent across services that validate the same token.

## Current Status

The following services are currently implemented and usable:

- `discovery-server`
- `api-gateway`
- `auth-service`
- `profile-service`
- `job-service`
- `application-service`
- `analytics-service`
- `interview-service`
- `notification-service`
- `subscription-service`

This means the project already supports service discovery, centralized routing, authentication, profile management, job management, application lifecycle management, recruiter and platform analytics, interview scheduling, notification history, and recruiter subscription management as the current working backend foundation.

## Planned / Upcoming Services

The following services are planned for future implementation and should not be considered completed yet:

- None at the moment in the current backend scope

## Notes for Demo / GitHub

- This repository reflects the current backend progress honestly across the currently implemented services, including `subscription-service`.
- The current setup is suitable for demo, placement discussion, and incremental microservices expansion.
- For Docker-based runs, prefer the root `.env` workflow.

Built as part of the HireConnect microservices job portal project.

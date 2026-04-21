# HireConnect

HireConnect is a microservices-based job portal backend built with Spring Boot and Spring Cloud. The current implementation focuses on service discovery, centralized routing, authentication, and profile management for candidates and recruiters.

## Overview

The project is currently implemented up to these four services:

- `discovery-server`
- `api-gateway`
- `auth-service`
- `profile-service`

Supporting infrastructure used by the current stack:

- PostgreSQL
- Redis
- RabbitMQ
- Docker Compose

## Current Implemented Services

- `discovery-server`: Eureka service registry used for service discovery.
- `api-gateway`: single entry point for client requests with route forwarding and JWT-aware gateway security.
- `auth-service`: user registration, login, JWT token issuance, refresh token flow, token validation, and GitHub OAuth login.
- `profile-service`: candidate and recruiter profile management with secured CRUD APIs, resume upload support, and Swagger documentation.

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
       v
discovery-server :8761

Shared Infrastructure
  - PostgreSQL :5432
  - Redis :6379
  - RabbitMQ :5672
```

Current interaction flow:

1. `discovery-server` starts first and acts as the Eureka registry.
2. `auth-service`, `profile-service`, and `api-gateway` register with Eureka.
3. `api-gateway` routes client traffic to internal services using service discovery.
4. `auth-service` handles identity, login, refresh tokens, and OAuth callbacks.
5. `profile-service` exposes secured candidate and recruiter profile APIs.
6. JWT-based authentication is used across secured APIs so services can work behind the gateway cleanly.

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

Gateway routes currently available:

- `/auth/**`
- `/oauth2/**`
- `/login/**`
- `/profiles/**`

## How to Run the Project

### Local Development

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
cd profile-service
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

```powershell
cd api-gateway
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

### Docker Setup

Create a root `.env` file from `.env.example`:

```bash
cp .env.example .env
```

Start the current stack:

```powershell
docker compose up -d --build postgres redis rabbitmq discovery-server auth-service profile-service api-gateway
```

View logs if needed:

```powershell
docker compose logs -f discovery-server auth-service profile-service api-gateway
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

This means the project already supports service discovery, centralized routing, authentication, and profile management as the current working backend foundation.

## Planned / Upcoming Services

The following services are planned for future implementation and should not be considered completed yet:

- `job-service`
- `application-service`
- `interview-service`
- `notification-service`
- `subscription-service`
- `analytics-service`

## Notes for Demo / GitHub

- This repository reflects the current backend progress honestly up to the first four core services.
- The current setup is suitable for demo, placement discussion, and incremental microservices expansion.
- For Docker-based runs, prefer the root `.env` workflow.

Built as part of the HireConnect microservices job portal project.

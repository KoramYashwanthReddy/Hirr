# Docker Compose Environment Specification

## 1. Overview

HirrApp provides two Docker Compose configurations:
1. `docker-compose.yml`: Foundational infrastructure (PostgreSQL on port 5432, Redis on port 6379).
2. `docker-compose.microservices.yml`: Complete multi-service topology orchestrating the Edge Gateway, extracted microservices, PostgreSQL, and Redis.

---

## 2. Microservices Compose Topology (`docker-compose.microservices.yml`)

```yaml
version: '3.8'

services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: hyrrapp
      POSTGRES_USER: hyrrapp
      POSTGRES_PASSWORD: hyrrapp_password
    ports:
      - "5432:5432"

  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"

  gateway:
    build:
      context: .
      dockerfile: services/hyrrapp-gateway/Dockerfile
    ports:
      - "8080:8080"
    environment:
      SPRING_PROFILES_ACTIVE: docker
    depends_on:
      - billing-service
      - notification-service

  notification-service:
    build:
      context: .
      dockerfile: services/hyrrapp-notification-service/Dockerfile
    ports:
      - "8082:8082"
    depends_on:
      - postgres

  billing-service:
    build:
      context: .
      dockerfile: services/hyrrapp-billing-service/Dockerfile
    ports:
      - "8083:8083"
    depends_on:
      - postgres
```

---

## 3. Operational Commands

```powershell
# Start infrastructure and microservices
docker compose -f docker-compose.microservices.yml up -d

# Check running containers
docker compose -f docker-compose.microservices.yml ps

# Tail service logs
docker compose -f docker-compose.microservices.yml logs -f gateway

# Stop and remove containers
docker compose -f docker-compose.microservices.yml down
```

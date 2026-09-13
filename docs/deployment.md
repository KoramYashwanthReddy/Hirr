# Production Deployment Guide

## Pre-requisites
- Docker 24+ or Java 21 JRE
- PostgreSQL 16+ instance
- Configured environment variables (see `docs/configuration.md`)

## Docker Build & Launch
```bash
docker build -t hyrrapp:latest .
docker run -d --name hyrrapp -p 8080:8080 --env-file .env hyrrapp:latest
```

## Docker Compose Deployment
```bash
docker-compose up -d --build
```

## Verification
- Health Check: `GET http://localhost:8080/actuator/health`
- Liveness Probe: `GET http://localhost:8080/actuator/health/liveness`
- Readiness Probe: `GET http://localhost:8080/actuator/health/readiness`
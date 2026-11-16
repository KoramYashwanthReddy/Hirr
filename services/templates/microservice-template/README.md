# HirrApp Microservice Template

Canonical, production-grade Spring Boot 4.1 microservice template running on Java 21 LTS within the HirrApp microservices ecosystem.

## Features Included
- **Runtime**: Java 21 LTS, Spring Boot 4.1.x, Spring Web MVC.
- **Security**: Stateless Spring Security with JWT Bearer validation and inter-service HMAC authentication.
- **Observability**: Prometheus metrics, health & readiness probes (`/actuator/health/liveness`, `/readiness`), and W3C trace correlation.
- **API Contracts**: Standard `ApiResponse<T>`, `ErrorResponse`, and Jakarta `@Valid` request models.
- **Containerization**: Hardened multi-stage Alpine JRE container running as unprivileged user `10001:10001`.
- **Testing**: Pre-configured MockMvc integration tests and security slice tests.

## Build and Run

```bash
# Compile and test
./mvnw clean test

# Build executable Fat JAR
./mvnw clean package

# Run locally
java -jar target/hyrrapp-template-service-0.0.1-SNAPSHOT.jar
```

## Scaffolding a New Service

Use the platform provisioning tool to generate a new service from this template:
```powershell
.\scripts\services\provision-microservice.ps1 -ServiceName "analytics-service" -PackageName "com.hyrrapp.analytics" -Port 8085
```



# Local Development & Engineering Guide

## 1. Prerequisites & Tooling

To build, run, and test HirrApp locally, ensure the following developer environment dependencies are installed:

| Tool | Version Requirement | Verification Command | Notes |
|---|---|---|---|
| **Java Development Kit (JDK)** | **Java 21 LTS** | `java -version` | Project Loom virtual threads enabled |
| **Apache Maven** | **3.9.x** | `.\mvnw.cmd -v` | Use the repository embedded wrapper |
| **Node.js** | **v20.x or v22.x+** | `node -v` | Required for frontend contract and smoke tests |
| **PostgreSQL (Local Dev)** | **16.x** | Port 5432 running | Database `HyrrApp` (Protected; untouched by tests) |

---

## 2. Maven Build & Reactor Commands

The repository is organized into a hybrid dual-build layout:

### 2.1 Microservices Reactor Suite
Runs builds and tests across all child microservices (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`):
```powershell
.\mvnw.cmd clean test -f services/pom.xml
```
*Expected Result:* `BUILD SUCCESS`, 25/25 tests passing.

### 2.2 Core Backend Baseline Verification
Verifies the monolithic core platform packaging and structure:
```powershell
.\mvnw.cmd test -Dtest=BuildArchitectureBaselineTest
```
*Expected Result:* `BUILD SUCCESS`, 3/3 tests passing.

### 2.3 Package Standalone JARs
```powershell
# Package microservices
.\mvnw.cmd package -DskipTests -f services/pom.xml

# Package core backend
.\mvnw.cmd package -DskipTests
```

---

## 3. Running Services Concurrently

To run the complete HirrApp platform locally, start the services in separate terminal windows:

### Window 1 — Edge API Gateway (Port 8080)
```powershell
cd services/hyrrapp-gateway
..\..\mvnw.cmd spring-boot:run
```

### Window 2 — Notification Service (Port 8082)
```powershell
cd services/hyrrapp-notification-service
..\..\mvnw.cmd spring-boot:run
```

### Window 3 — Billing Service (Port 8083)
```powershell
cd services/hyrrapp-billing-service
..\..\mvnw.cmd spring-boot:run
```

### Window 4 — Core Monolithic Backend (Port 8081)
```powershell
.\mvnw.cmd spring-boot:run
```

---

## 4. Verification & Health Monitoring

Verify the runtime status of all services through their Actuator health probes:

```powershell
# Edge Gateway
curl http://localhost:8080/actuator/health
# {"status":"UP"}

# Notification Service
curl http://localhost:8082/actuator/health
# {"status":"UP"}

# Billing Service
curl http://localhost:8083/actuator/health
# {"status":"UP"}

# Core Backend
curl http://localhost:8081/actuator/health
# {"status":"UP"}
```

### Execute Automated Baseline Script
```powershell
powershell -ExecutionPolicy Bypass -File scripts\verify-baseline.ps1
```

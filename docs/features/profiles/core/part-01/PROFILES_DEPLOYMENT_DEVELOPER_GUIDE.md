# HIRRAPP — PROFILES MODULE 30: DEVELOPER & DEPLOYMENT GUIDE

**Module:** Module 30 — Profiles Platform Optimization, Documentation, Operational Readiness & Final Handover  
**Target Audience:** Software Engineers, DevOps Engineers, System Administrators, QA Leads  
**Version:** 1.0.0  
**Verification Date:** October 20, 2026  

---

## 1. PREREQUISITES & ENVIRONMENT REQUIREMENTS

Before running, testing, or deploying HirrApp Profiles, ensure your host environment meets the following specifications:

| Component | Minimum Version | Verified In Repository | Notes |
| :--- | :--- | :--- | :--- |
| **Java JDK** | OpenJDK 21 LTS | Java 21 (x64) | Tested on Java 21 with Spring Boot 3.3.x |
| **Build Tool** | Apache Maven 3.9+ | `./mvnw.cmd` / `./mvnw` | Wrapper script included in project root |
| **Database** | PostgreSQL 15+ | PostgreSQL 16 (Local) / H2 (Tests) | UTF-8 encoding required |
| **Operating System** | Linux, macOS, or Windows | Windows 11 / Linux (Ubuntu 22.04 LTS) | Shell scripts use bash/powershell |
| **Node.js (Optional)** | Node 18+ (Dev HTTP server) | Built-in Spring Boot static server | Frontend is Vanilla HTML/CSS/JS |

---

## 2. LOCAL ENVIRONMENT SETUP

### 2.1 Clone and Directory Structure
```bash
# Navigate to the project root directory
cd careertrack-backend
```

### 2.2 Local Database Provisioning (PostgreSQL)
Ensure PostgreSQL is running locally and provision the application database:
```sql
-- Connect via psql as superuser
CREATE DATABASE hyrrapp_db;
CREATE USER hyrrapp_user WITH ENCRYPTED PASSWORD 'local_dev_password';
GRANT ALL PRIVILEGES ON DATABASE hyrrapp_db TO hyrrapp_user;
```

### 2.3 Configuration Variables (`application.yaml`)
Local default configuration is managed in `src/main/resources/application.yaml`. For local development, set environment variables or override via command line:

```bash
# Required environment variables for local backend execution
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/hyrrapp_db
export SPRING_DATASOURCE_USERNAME=hyrrapp_user
export SPRING_DATASOURCE_PASSWORD=local_dev_password
export HYRRAPP_JWT_SECRET=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970
export HYRRAPP_PROFILE_DOCUMENT_STORAGE_DIR=./data/documents
```

On Windows (PowerShell):
```powershell
$env:SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/hyrrapp_db"
$env:SPRING_DATASOURCE_USERNAME="hyrrapp_user"
$env:SPRING_DATASOURCE_PASSWORD="local_dev_password"
$env:HYRRAPP_JWT_SECRET="404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970"
$env:HYRRAPP_PROFILE_DOCUMENT_STORAGE_DIR="./data/documents"
```

---

## 3. DATABASE SETUP & MIGRATION STRATEGY

### 3.1 Migration Architecture
HirrApp uses a dual schema strategy:
1. **Baseline Schema:** `src/main/resources/schema.sql` contains the comprehensive DDL for initial table generation.
2. **Versioned Flyway Migrations:** Located in `src/main/resources/db/manual/`:
   * `V62_1__canonical_profile_and_company_data_architecture.sql`: Canonical profile, user extensions, company structures.
   * `V62_2__profile_subsections_and_search_indexes.sql`: Subsections (education, experience, projects, skills, etc.) and search indexes.
   * `V62_3__company_verification_and_work_profiles.sql`: Verification workflows, company work profiles.
   * `V62_4__indexes_and_privacy_optimizations.sql`: Privacy controls, recruiter discovery indexes.
   * `V62_5__company_branding_and_media_assets.sql`: Logos, banners, media metadata.
   * `V62_6__company_verification_documents_and_review.sql`: Verification proof uploads, admin audit queue.
   * `V62_7__consent_data_export_deletion_and_retention.sql`: GDPR/Privacy consent logs and deletion queue.

### 3.2 Hibernate Validation Mode
`spring.jpa.hibernate.ddl-auto` is set to `validate`. Hibernate **never** creates or modifies tables at runtime in staging or production. This guarantees schema determinism and prevents accidental data loss.

---

## 4. STARTING THE BACKEND & FRONTEND

### 4.1 Running the Backend
Using the included Maven wrapper:
```bash
# Linux / macOS
./mvnw spring-boot:run

# Windows
.\mvnw.cmd spring-boot:run
```

The application starts on port `8080` (or `server.port` specified in `application.yaml`).

### 4.2 Accessing the Frontend
All frontend assets reside in `src/main/resources/static/app/`. When the Spring Boot application is running, static assets are served directly from the embedded Tomcat container:

| Workspace / Interface | URL Path |
| :--- | :--- |
| **Candidate Dashboard** | `http://localhost:8080/app/user/dashboard/index.html` |
| **Candidate Profile Editor** | `http://localhost:8080/app/user/profile/profile.html` |
| **Public Candidate Profile** | `http://localhost:8080/app/user/view-profile/view-profile.html?userId={id}` |
| **Recruiter Candidate Discovery** | `http://localhost:8080/app/recruiter/candidate-profile/candidate-profile.html` |
| **Recruiter Analytics** | `http://localhost:8080/app/recruiter/analytics/analytics.html` |
| **Company Owner Profile** | `http://localhost:8080/app/company-owner/organization/company-profile/company-profile.html` |
| **Company Admin Profile** | `http://localhost:8080/app/company-admin/profile/index.html` |
| **Hiring Manager Candidates** | `http://localhost:8080/app/hiring-manager/candidates/index.html` |
| **Interviewer Work Profile** | `http://localhost:8080/app/interviewer/profile/profile.html` |
| **Admin Governance & Oversight** | `http://localhost:8080/app/admin/dashboard/index.html` |

---

## 5. TESTING & VERIFICATION COMMANDS

### 5.1 Running the Full Profiles Suite
```bash
# Windows
.\mvnw.cmd test "-Dtest=com.hyrrapp.modules.profile.**.*Test,com.hyrrapp.modules.company.controller.*ProfileIntegrationTest,com.hyrrapp.modules.user.controller.AdminProfileGovernanceSecurityTest"

# Linux / macOS
./mvnw test "-Dtest=com.hyrrapp.modules.profile.**.*Test,com.hyrrapp.modules.company.controller.*ProfileIntegrationTest,com.hyrrapp.modules.user.controller.AdminProfileGovernanceSecurityTest"
```
*Expected Result:* 274 tests run, 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`).

### 5.2 Building the Production Executable JAR
```bash
# Package backend JAR (skipping test execution for fast packaging)
.\mvnw.cmd clean package -DskipTests
```
The deployable artifact is generated at:  
`target/careertrack-backend-0.0.1-SNAPSHOT.jar`

---

## 6. PRODUCTION DEPLOYMENT PROCEDURE

### 6.1 Containerized / Linux Service Deployment
1. **Pre-Deployment Checklist:**
   * Verify PostgreSQL connectivity and database backup.
   * Verify all required environment variables are exported.
   * Ensure directory permissions on persistent storage volume for documents (`/var/hyrrapp/documents`).
2. **Launch with Executable JAR:**
```bash
java -Xms1024m -Xmx2048m \
  -Dspring.profiles.active=prod \
  -Dserver.port=8080 \
  -jar /opt/hyrrapp/careertrack-backend-0.0.1-SNAPSHOT.jar
```

### 6.2 Required Production Environment Variables
| Environment Variable | Description | Example |
| :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | `prod` |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC connection URL | `jdbc:postgresql://db.internal:5432/hyrrapp` |
| `SPRING_DATASOURCE_USERNAME`| PostgreSQL application user | `hyrrapp_app` |
| `SPRING_DATASOURCE_PASSWORD`| Secure database password | `[REDACTED_SECRET]` |
| `HYRRAPP_JWT_SECRET` | 256-bit HMAC secret for JWT signing | `[REDACTED_SECRET]` |
| `HYRRAPP_PROFILE_DOCUMENT_STORAGE_DIR` | Mount path for document storage | `/mnt/storage/documents` |

---

## 7. POST-DEPLOYMENT SMOKE TESTS

Execute these smoke checks immediately after deploying to a new environment:

1. **Application Health & Liveness:**
   * `GET /actuator/health` -> Returns `{"status":"UP"}`.
2. **Candidate Authentication & Profile Retrieval:**
   * Login with a candidate test account to receive JWT.
   * `GET /api/profiles/me` -> Verify HTTP 200 and candidate profile DTO.
3. **Public Profile Privacy Masking:**
   * Request public view: `GET /api/public/profiles/{publicSlug}`.
   * Verify contact details and private sections are omitted.
4. **Company Profile & Active Context:**
   * Login with a Company Owner account.
   * `GET /api/companies/me` -> Verify authorized company metadata.
5. **Document Upload & Storage:**
   * Upload sample PDF resume: `POST /api/profiles/documents/resume`.
   * Verify HTTP 201, download file using authorized token, verify file integrity.
6. **Analytics Endpoints:**
   * Candidate health: `GET /api/profiles/analytics/health`.
   * Recruiter discovery: `GET /api/profiles/analytics/recruiter/discovery`.
   * Company health: `GET /api/profiles/analytics/company/{companyId}/health`.
   * Admin governance: `GET /api/profiles/analytics/admin/overview`.

---

## 8. TROUBLESHOOTING & FAILURE RECOVERY

### 8.1 Common Operational Issues
* **Issue: `SchemaValidationException: Table '...' not found` on startup**
  * *Cause:* Hibernate `ddl-auto: validate` is enabled but database migrations have not been applied.
  * *Solution:* Apply Flyway migrations `V62_1` through `V62_7` or execute `src/main/resources/schema.sql`.
* **Issue: `SecurityException: Cannot store file outside target directory`**
  * *Cause:* An uploaded filename contained relative path traversal characters (`../`).
  * *Solution:* Normal security defense is working as expected. Verify client is sending sanitized filenames.
* **Issue: `403 Forbidden` on Company Endpoints**
  * *Cause:* Missing `X-Company-Context-Id` or user is not an active member of the requested company.
  * *Solution:* Check `company_members` table for active membership status and ensure client passes company context header.

### 8.2 Database Backup & Rollback Protocol
1. **Pre-Migration Backup:** Always take a consistent PostgreSQL snapshot before running migrations:
   ```bash
   pg_dump -h db.internal -U hyrrapp_user -Fc hyrrapp > pre_migration_backup_$(date +%Y%m%d%H%M%S).dump
   ```
2. **Rollback Policy:**
   * Do not drop or delete columns with live production data.
   * If a migration fails mid-way, inspect Flyway schema history (`flyway_schema_history`) and restore from the pre-migration snapshot.

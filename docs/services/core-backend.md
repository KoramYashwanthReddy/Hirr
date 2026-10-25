# Core Backend Monolithic Service (`hyrrapp`)

## 1. Overview

The **Core Backend Platform** (`hyrrapp`) runs on port **8081** as the central recruitment platform engine.

It houses the high-integrity domain kernels:
* Identity & Access Management (User credentials, JWT issuance, roles)
* Company & Tenant Management (Organization directory, branding, recruiters)
* Job Postings & Dynamic Form Engine (Custom application forms, requirements)
* Candidate Profiles & Resumes (Professional experience, education, portfolio)
* Job Applications & Recruitment Pipeline (Application state machine, Kanban transitions)
* Interview Scheduling & Calendar Integrations (Interviewer availability, slot bookings)

---

## 2. Technology & Build Architecture

* **Packaging**: Standalone Spring Boot fat JAR (`hyrrapp-0.0.1-SNAPSHOT.jar`)
* **POM**: `pom.xml` managing `com.hyrrapp:hyrrapp`
* **Entry Point**: `com.hyrrapp.HyrrAppApplication`
* **Persistence**: Connects to PostgreSQL on port 5432 (local dev) or designated production cluster.
* **Testing**: `BuildArchitectureBaselineTest` asserts packaging, Java 21 runtime, and module directory structure.

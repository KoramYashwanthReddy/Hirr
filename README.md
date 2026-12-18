# HirrApp

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Java](https://img.shields.io/badge/Java-21%2B-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1.1-brightgreen.svg)](pom.xml)
[![Pre-Release](https://img.shields.io/badge/Version-0.1.0--alpha.1-informational.svg)](CHANGELOG.md)

HirrApp is an open-source recruitment platform for candidate discovery, employer job management, and hiring workflows, licensed under the [Apache License, Version 2.0](LICENSE). This repository contains a Java 21 / Spring Boot 4 backend, two maintained browser UI surfaces, and an optional 15-module Maven service reactor.

> **Repository status:** This README describes the code and deployment configuration present in this repository. It does not claim that every feature, service, integration, or security control is enabled in every environment, or that the platform has completed an external security or compliance certification.

## Product capabilities

- Candidate accounts, profiles, resumes, job discovery, applications, and referrals.
- Employer and company workflows, job postings, applicant pipelines, interviews, and evaluations.
- Platform operations including administration, moderation, analytics, and fraud-related workflows.
- Configurable billing, notifications, integrations, and realtime capabilities where the relevant provider and runtime are configured.

See the [feature documentation catalog](docs/features/README.md) for feature-level behavior and limitations.

## Architecture

The repository supports two backend execution profiles. They are separate deployment shapes; the presence of a service in the Maven reactor does not mean it is started or routed in every profile.

| Profile | Description | Local configuration |
|---|---|---|
| Core application | Modular Spring Boot application backed by PostgreSQL, with Redis and provider integrations available when configured. | `docker-compose.yml` |
| Service reactor | Maven reactor containing the gateway, shared code, and domain services. The microservices compose profile starts a configured subset of services with PostgreSQL, Redis, Kafka, and OpenSearch. | `services/pom.xml`, `docker-compose.microservices.yml` |

The browser code has two maintained surfaces: role workspaces under `frontend/app/` and a Vite/React/TypeScript application under `frontend/src/`. Check the selected frontend entry point, proxy, and deployment configuration before assuming route or authentication behavior.

```mermaid
flowchart LR
    User[Candidate, employer, recruiter, operator] --> UI[Browser workspaces / React app]
    UI --> Edge[Configured frontend proxy or gateway]
    Edge --> Core[Core Spring Boot application]
    Edge -. selected profile .-> Reactor[Configured reactor services]
    Core --> PostgreSQL[(PostgreSQL)]
    Core -. when enabled .-> Redis[(Redis)]
    Reactor -. configured profile .-> Infra[Kafka / OpenSearch]
    Core --> Providers[Configured external providers]
```

For component ownership, data relationships, and workflow diagrams, see the [architecture documentation](docs/architecture/README.md), [API inventory](docs/architecture/api-inventory.md), and [component UML](docs/architecture/component-overview.puml).

## Technology

- **Backend:** Java 21, Spring Boot 4.1.1, Maven, Spring MVC, Spring Security, Spring Data JPA.
- **Data and infrastructure:** PostgreSQL; configurable Redis; Kafka and OpenSearch in the service reactor profile.
- **Web:** HTML, CSS, JavaScript role workspaces and a React 19 / TypeScript 5.7 / Vite application.
- **Packaging and deployment:** Docker Compose for local profiles; Kubernetes manifests under `deploy/k8s/`.

Treat configuration files as authoritative for what is enabled in a particular run.

## Repository map

| Path | Responsibility |
|---|---|
| `src/main/java/com/hyrrapp/` | Core backend application and domain modules |
| `src/main/resources/` | Backend configuration and database resources |
| `services/` | Optional service reactor and shared service code |
| `frontend/app/`, `frontend/auth/`, `frontend/js/` | Role workspaces, authentication pages, and shared browser utilities |
| `frontend/src/` | Vite, React, and TypeScript application |
| `deploy/`, `Dockerfile`, `docker-compose*.yml` | Container and deployment configuration |
| [scripts/](scripts/README.md) | Database maintenance, testing, verification, and recovery utilities |
| `performance-tests/` | Performance test scenarios |
| [docs/](docs/README.md) | Architecture, operations, quality, and feature documentation |
| `rules/` | Frontend, backend, and database engineering standards |

## Prerequisites

- Java 21
- Docker Desktop with Docker Compose for container-based local profiles
- Node.js and npm for frontend development
- Git

Maven is available through the repository wrapper (`mvnw` / `mvnw.cmd`). Database and cache services may be needed for workflows that use them.

## Local development

1. Copy `.env.example` to `.env` in the repository root.
2. Set unique local values for required database, JWT, and internal service credentials. Configure provider credentials only when exercising those integrations.
3. Start the core local profile with `docker compose up --build`.
4. For backend development outside Compose, start PostgreSQL and any required dependencies, configure the environment, then run `./mvnw spring-boot:run` (Windows: `.\mvnw.cmd spring-boot:run`).
5. For frontend development, install dependencies from `frontend/` with `npm ci`, then run `npm run dev` from that directory.

The compose file requires `DB_PASSWORD`, `JWT_SECRET`, `JWT_SERVICE_SECRET`, and `HYRRAPP_INTERNAL_SERVICE_KEY`. `JWT_SERVICE_SECRET` must be independently generated and differ from `JWT_SECRET`. Keep real values in the ignored `.env` or a secret manager; never commit production credentials or copy secrets into issues, logs, or documentation. Follow the [operations index](docs/operations/README.md) for configuration details.

To start the service reactor profile, configure its required environment and use `docker compose -f docker-compose.microservices.yml up --build`. Check the compose file and gateway configuration for the exact services and routes enabled by that profile.

## Common commands

Run from the repository root unless a command says otherwise:

```powershell
# Core backend build and tests
.\mvnw.cmd test

# Service reactor build and tests
.\mvnw.cmd -f services/pom.xml test

# Frontend tests and production build
npm --prefix frontend test
npm --prefix frontend run build

# Core backend
.\mvnw.cmd spring-boot:run

# Core local container profile
docker compose up --build
```

Some commands require configured services, environment variables, or network access to resolve dependencies. These are available workflows, not a claim that checks have passed for the current checkout. CI workflows in `.github/workflows/` define automated checks; consult the [quality index](docs/quality/README.md) before relying on a particular result.

## Security and operational guidance

- Authentication, authorization, and tenant scope are enforced by backend policies; browser state is not an authority for access decisions.
- Keep secrets server-side and configure them through local environment or deployment secret mechanisms.
- Use the provided health and deployment configuration as a starting point, then validate it against the target environment and operational requirements.
- Review the [standards index](docs/standards/README.md), [operations index](docs/operations/README.md), and [quality index](docs/quality/README.md) before preparing a release.

These statements describe repository guidance and configuration. They are not a claim of production readiness, a service-level objective, a disaster recovery guarantee, or regulatory compliance.

## Documentation

Start at the [engineering documentation index](docs/README.md). Key references:

- [Backend architecture](docs/architecture/README.md)
- [Frontend architecture](docs/architecture/frontend.md)
- [API inventory](docs/architecture/api-inventory.md)
- [Component UML](docs/architecture/component-overview.puml)
- [Operations index](docs/operations/README.md)
- [Quality index](docs/quality/README.md)
- [Standards index](docs/standards/README.md)
- [Feature catalog](docs/features/README.md)

## Contributing

- Keep changes within the architecture and technology choices already established by the repository.
- Preserve authorization, tenant isolation, API compatibility, and data ownership boundaries.
- Update the owning feature and contract documentation when behavior changes.
- Record which checks were run and their results; do not report unrun checks as passing.


# Deployment & CI/CD

HirrApp provides four repository-defined deployment/execution configurations. Treat each Compose file or Kubernetes manifest as authoritative for what is started in that profile.

| Mode | Entry / Manifests | Status | Guide |
| --- | --- | --- | --- |
| **Core Monolith Compose** | `Dockerfile`, `docker-compose.yml` | `IMPLEMENTED_UNVERIFIED` (`config --quiet` passed `2026-12-02`) | [Docker & Compose](docker-and-compose.md) |
| **Microservices Reactor Compose** | `docker-compose.microservices.yml`, `docker-compose.microservices.dev.yml` | `IMPLEMENTED_UNVERIFIED` | [Docker & Compose](docker-and-compose.md) |
| **Production TLS Compose** | `docker-compose.prod.yml`, `deploy/prod/` | `IMPLEMENTED_UNVERIFIED` | [Docker & Compose](docker-and-compose.md) |
| **Kubernetes (Kustomize)** | `deploy/k8s/` (`14` manifests + `kustomization.yaml`) + `deploy/egress/` | `IMPLEMENTED_UNVERIFIED` | [Kubernetes & Egress](kubernetes-and-egress.md) |
| **GitHub Actions CI/CD** | `.github/workflows/` (`4` pipelines + `docs-validation.yml`) | `IMPLEMENTED_UNVERIFIED` | [CI/CD Pipeline](ci-cd-pipeline.md) |

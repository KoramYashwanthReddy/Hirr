# System context

HirrApp supports job seekers, recruiters, employers, interviewers, and platform administrators through role-oriented browser workspaces and HTTP APIs. The backend combines a domain-rich Spring Boot application with a service reactor. PostgreSQL provides transactional storage; Redis supports configured caching and coordination. External integrations include mail, OAuth, calendar, payment, and ATS providers.

```mermaid
flowchart TB
    Browser[Role-based browser UI] --> Ingress[Gateway or configured ingress]
    Ingress --> Core[Core Spring Boot application]
    Ingress --> Services[Domain services]
    Core --> Identity[Identity and authorization]
    Core --> DB[(PostgreSQL)]
    Services --> DB
    Core --> Redis[(Redis)]
    Core --> Providers[External providers]
    Services --> Providers
```

## Trust boundaries

1. Public traffic enters through configured ingress; internal routes and headers must not be forgeable from outside.
2. Verified identity establishes the principal; backend authorization enforces role and tenant scope.
3. Service-to-service calls use environment-provided keys and trusted caller checks.
4. Webhooks remain untrusted until signature, timestamp, and deduplication checks succeed.
5. Provider credentials remain server-side and are encrypted or supplied by the deployment secret store.

This is a conceptual view, not proof of production topology. Check compose files, service configuration, and deployment manifests for the active environment.

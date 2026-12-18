# Engineering & Developer Onboarding

## Prerequisites

- **Java:** 21 LTS
- **Maven:** Use `./mvnw` (`mvnw.cmd` on Windows)
- **Node.js & npm:** Required for `frontend/` (`npm --prefix frontend ci`)
- **Docker Desktop:** Required for Compose profiles and isolated PostgreSQL/Redis test scripts

## Local Setup & Verification Commands

```powershell
# 1. Configure local environment (never commit .env)
Copy-Item .env.example .env

# 2. Core backend compile & targeted tests
.\mvnw.cmd test-compile
.\mvnw.cmd test -Dtest=OutboundNetworkSecurityServiceTest

# 3. Service reactor tests
.\mvnw.cmd -f services/pom.xml test

# 4. Frontend tests & production build
npm --prefix frontend test
npm --prefix frontend run build

# 5. Documentation & secret hygiene validation
.\scripts\audit\validate-docs.ps1
```

## Engineering References

- [15-Module Services Reactor](services-reactor.md)
- [Extending & Reusing HirrApp Components](extending-and-reusing.md)
- [Architecture Decision Records (ADRs)](adrs/README.md)
- [Repository Rules](../standards/README.md)

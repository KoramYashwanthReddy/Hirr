# Module 124 Implementation Map

- Module 124: Software Supply-Chain Security and Dependency Vulnerability Management
- Invariants: `INV-SSC-01` through `INV-SSC-08`.
- Maven and npm dependency inventories are represented with package URLs, checksums, vulnerability severity, reachability, and time-bounded exceptions.
- CycloneDX v1.6 SBOM generation is configured for build evidence.
- Auditor Zero-Mutation Guard: auditors cannot approve exceptions or alter remediation state.
- CI boundary: dependency and secret-hygiene checks are defined in the CI workflow; a successful local backend build still requires dependency resolution.
- Verification: `frontend/tests/module124-supply-chain.test.mjs`.

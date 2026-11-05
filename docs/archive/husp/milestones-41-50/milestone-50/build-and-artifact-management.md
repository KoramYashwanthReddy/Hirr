# Hirr Unified Search Platform (HUSP) — Module 50: Build and Artifact Management

## 1. Build and Packaging Process

The Hirr Unified Search Platform (`hyrrapp-search-service`) is built and packaged using the project's standard Apache Maven build system and Spring Boot packaging conventions.

### 1.1 Canonical Build Commands

| Purpose | Exact Command Line | Expected Outcome |
|---|---|---|
| **Compilation & Test** | `.\mvnw.cmd -f services/pom.xml -pl hyrrapp-search-service clean test` | 720+ tests pass with 0 failures; compiled classes in `target/classes`. |
| **Executable Packaging** | `.\mvnw.cmd -f services/pom.xml -pl hyrrapp-search-service package -DskipTests` | Produces executable Uber-JAR in `target/hyrrapp-search-service-0.0.1-SNAPSHOT.jar`. |
| **CycloneDX SBOM Generation** | `.\mvnw.cmd -f services/pom.xml -pl hyrrapp-search-service cyclonedx:makeBom` | Generates spec version 1.6 software bill of materials in `target/bom.json` and `target/bom.xml`. |
| **Container Build** | `docker build -t hyrrapp-search-service:latest -f services/hyrrapp-search-service/Dockerfile services/hyrrapp-search-service` | Multi-stage OCI container image built on Temurin 21 JRE Alpine. |

---

## 2. Artifact Identification & Traceability Matrix

Every build artifact produced by the release pipeline must be uniquely identifiable and traceable back to the source commit:

| Traceability Property | Extraction Method / Source | Example Value |
|---|---|---|
| **Service Name** | `pom.xml` (`<artifactId>`) | `hyrrapp-search-service` |
| **Artifact Version** | `pom.xml` (`<version>`) | `0.0.1-SNAPSHOT` |
| **Source Commit SHA** | Git metadata (`git rev-parse HEAD`) | `5bcd6c9537afb2a2c45b11b0eee4bdf725adf33c` |
| **Short SHA Tag** | Git short hash (`git rev-parse --short HEAD`) | `5bcd6c9` |
| **OCI Image Reference** | GitHub Container Registry (`ghcr.io`) | `ghcr.io/hirrapp/hyrrapp-search-service:5bcd6c9` |
| **Immutable Digest** | Docker content digest (`sha256:...`) | `sha256:d8c6b7e5f...` |
| **CycloneDX SBOM** | `target/classes/META-INF/sbom/application.cdx.json` | CycloneDX JSON v1.6 with 148 verified component dependencies |

---

## 3. Dependency Governance and Enforcer Rules

The reactor build in `services/pom.xml` executes the `maven-enforcer-plugin` during the `validate` phase to guarantee:
1. **Java 21 LTS Compatibility**: Enforces `[21,)`; builds fail if executed on legacy Java 17 or Java 11.
2. **Maven Governance**: Enforces `[3.8.0,)` to guarantee reproducible dependency resolution.
3. **Banned Vulnerable Dependencies**: Strictly excludes vulnerable legacy libraries (e.g. `log4j-core < 2.17.1`, `commons-collections < 3.2.2`, `snakeyaml < 2.0`).
4. **Duplicate Version Ban**: Guarantees zero conflicting dependency versions across the reactor.


# HirrApp Notification Service — SBOM Generation & Verification

## 1. SBOM Specification & Technology Choice
HirrApp utilizes the **CycloneDX** standard developed by OWASP for machine-readable Software Bill of Materials (SBOM) generation.

- **Standard:** CycloneDX
- **Specification Version:** `1.6`
- **Output Formats:** JSON (`bom.json`, `application.cdx.json`) and XML (`bom.xml`)
- **Plugin:** `org.cyclonedx:cyclonedx-maven-plugin:2.9.1`
- **Component Scope:** 141 direct and transitive dependencies including runtime, compile-time, and test frameworks.

---

## 2. Configuration Details
In `services/pom.xml`, the plugin is configured with:
```xml
<plugin>
    <groupId>org.cyclonedx</groupId>
    <artifactId>cyclonedx-maven-plugin</artifactId>
    <version>2.9.1</version>
    <configuration>
        <projectType>application</projectType>
        <schemaVersion>1.6</schemaVersion>
        <includeBomSerialNumber>true</includeBomSerialNumber>
        <outputFormat>all</outputFormat>
        <outputName>bom</outputName>
    </configuration>
</plugin>
```

---

## 3. Execution Commands
To generate the SBOM standalone without running full tests:
```bash
./mvnw cyclonedx:makeBom -f services/hyrrapp-notification-service/pom.xml -DskipTests
```
On Windows:
```powershell
.\mvnw.cmd cyclonedx:makeBom -f services/hyrrapp-notification-service/pom.xml -DskipTests
```

---

## 4. Output Locations & Artifacts
1. **Target Artifacts:**
   - `services/hyrrapp-notification-service/target/bom.json` (Primary JSON SBOM)
   - `services/hyrrapp-notification-service/target/bom.xml` (XML SBOM)
2. **Packaged Inside JAR:**
   - `services/hyrrapp-notification-service/target/classes/META-INF/sbom/application.cdx.json`
   - Automatically included in the root of the packaged Spring Boot executable JAR under `/BOOT-INF/classes/META-INF/sbom/application.cdx.json`.

---

## 5. Verification & Validation Procedure
The SBOM integrity is verified programmatically both in CI/CD pipelines and automated JUnit test suites (`TC-47-01` in `Module47SoftwareSupplyChainSecurityTest`):
1. **File Existence & Non-Empty Check:**
   ```bash
   test -s services/hyrrapp-notification-service/target/bom.json
   ```
2. **Schema & Format Validation:**
   ```bash
   grep -q '"bomFormat"[[:space:]]*:[[:space:]]*"CycloneDX"' services/hyrrapp-notification-service/target/bom.json
   grep -q '"specVersion"[[:space:]]*:[[:space:]]*"1.6"' services/hyrrapp-notification-service/target/bom.json
   ```
3. **Component Count & Hashing:**
   The output JSON contains 141 components with complete MD5, SHA-1, SHA-256, SHA-384, and SHA-512 cryptographic digests.


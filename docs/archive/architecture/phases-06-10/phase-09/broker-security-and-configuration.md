# Module 09 — Message Broker Security, Authentication & Configuration

## 1. Broker Authentication & Transport Security

Connecting to Apache Kafka or any distributed message broker in HirrApp must comply with the enterprise security baseline established in Modules 05, 06, and 07:

```mermaid
flowchart LR
    subgraph ClientLayer ["Microservice Client (Producer / Consumer)"]
        CONF[KafkaPlatformProperties] --> JAAS[SASL JAAS Configuration]
        CONF --> SSL[SSL / TLS Truststore]
    end

    subgraph TransportLayer ["Encrypted Network Channel"]
        JAAS --> TLS["mTLS / TLS 1.3 Encryption\n(Port 9093 / 9094)"]
        SSL --> TLS
    end

    subgraph KafkaBrokers ["Authorized Kafka Broker Cluster"]
        TLS --> AUTH{SASL/SCRAM-SHA-512\nAuthentication Check}
        AUTH -- Valid --> ACL{Topic ACL Authorization\nRead / Write Check}
        ACL -- Authorized --> PARTITION[Topic Partition Commit Log]
        AUTH -- Invalid --> REJECT[Disconnect Client / Reject Connection]
        ACL -- Denied --> DENY[Return TopicAuthorizationException]
    end
```

---

## 2. Security Standards by Environment

| Configuration Parameter | Local / Dev / Unit Test | Staging Environment | Production Environment |
| :--- | :--- | :--- | :--- |
| **`security.protocol`** | `PLAINTEXT` (Embedded/Local) | `SASL_SSL` | `SASL_SSL` |
| **`sasl.mechanism`** | None | `SCRAM-SHA-512` | `SCRAM-SHA-512` |
| **`ssl.truststore.location`** | None | `/vault/secrets/kafka.truststore.jks` | `/vault/secrets/kafka.truststore.jks` |
| **`ssl.endpoint.identification.algorithm`** | None | `https` (SNI hostname validation) | `https` (SNI hostname validation) |
| **Credential Delivery** | In-memory properties | Environment variables via K8s Secret | Environment variables via HashiCorp Vault / K8s CSI Driver |

---

## 3. Topic Authorization Model (Least Privilege ACLs)

Topic permissions in Kafka must follow strict least-privilege principles based on domain ownership:

| Service Identity | Permitted Topics (Write / Produce) | Permitted Topics (Read / Consume) | Prohibited Actions |
| :--- | :--- | :--- | :--- |
| **`hyrrapp-job-service`** | `hyrrapp.jobs.*` | `hyrrapp.company.*`, `hyrrapp.billing.*` | Cannot write to `hyrrapp.application.*` or `hyrrapp.billing.*` |
| **`hyrrapp-application-service`** | `hyrrapp.application.*` | `hyrrapp.jobs.*`, `hyrrapp.interview.*` | Cannot write to `hyrrapp.jobs.*` |
| **`hyrrapp-interview-service`** | `hyrrapp.interview.*` | `hyrrapp.application.*` | Cannot write to `hyrrapp.company.*` |
| **`hyrrapp-billing-service`** | `hyrrapp.billing.*` | `hyrrapp.company.*`, `hyrrapp.jobs.*` | Cannot write to `hyrrapp.identity.*` |
| **`hyrrapp-notification-service`**| `hyrrapp.notifications.*` | `hyrrapp.jobs.*`, `hyrrapp.application.*`, `hyrrapp.interview.*`, `hyrrapp.identity.*` | Cannot write to transactional business topics |

---

## 4. Sensitive Data Minimization & Leakage Prevention

As implemented in [`EventSchemaValidator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/event/catalog/EventSchemaValidator.java), all event envelopes and payloads undergo structural inspection before publishing:

### 4.1 Forbidden Field List
Any payload containing field names matching the following tokens is rejected immediately with a validation error:
- `password`, `passwordhash`
- `secret`, `privatekey`, `apikey`
- `accesstoken`, `refreshtoken`, `jwt`
- `creditcard`, `cvv`, `ssn`

### 4.2 Logging Redaction
- In accordance with Module 07, event logging uses [`SensitiveDataRedactor`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java).
- Entire event payloads are **never logged indiscriminately** at `INFO` level. Only `eventId`, `eventType`, `producer`, `tenantId`, and `correlationId` are recorded in application logs.

---

## 5. Unverified Security Assumptions & Known Constraints

1. **Test Environment Isolation**: In local and automated test environments, live Kafka brokers are not mandatory; unit and contract tests run completely in-memory against `EnterpriseEventBus` without connecting to external networks.
2. **Network Perimeter**: Production Kafka clusters must reside in isolated VPC subnets with NetworkSecurityPolicies blocking external ingress from outside the Kubernetes cluster.


# Configuration and Infrastructure Handover

## 1. Configuration Strategy
HUSP adheres to 12-factor application configuration principles:
* Environment variables supply environment-specific credentials and hostnames.
* `application.yml` provides production-ready defaults and configuration catalog schemas.
* Zero hardcoded secrets exist in source code or committed property files.

## 2. Infrastructure Environment Variables
| Environment Variable | Description | Default / Example Value | Secret Classification |
| :--- | :--- | :--- | :--- |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC connection URL | `jdbc:postgresql://localhost:5432/hyrrapp_search` | Standard Config |
| `SPRING_DATASOURCE_USERNAME` | Database username | `hyrrapp_user` | Standard Config |
| `SPRING_DATASOURCE_PASSWORD` | Database password | Injected via Secret Store / Vault | **RESTRICTED SECRET** |
| `OPENSEARCH_HOSTS` | OpenSearch HTTP hosts | `http://localhost:9200` | Standard Config |
| `OPENSEARCH_USERNAME` | OpenSearch HTTP basic username | `admin` | Standard Config |
| `OPENSEARCH_PASSWORD` | OpenSearch HTTP basic password | Injected via Secret Store / Vault | **RESTRICTED SECRET** |
| `SPRING_DATA_REDIS_HOST` | Redis host | `localhost` | Standard Config |
| `SPRING_DATA_REDIS_PORT` | Redis port | `6379` | Standard Config |
| `SPRING_DATA_REDIS_PASSWORD` | Redis auth password | Injected via Secret Store / Vault | **RESTRICTED SECRET** |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | Kafka broker list | `localhost:9092` | Standard Config |
| `JWT_SECRET` | Cryptographic HMAC signing secret | Injected via Secret Store / Vault | **RESTRICTED SECRET** |

## 3. Configuration Safety Invariants
1. Actuator endpoint `/actuator/env` is disabled in public configurations.
2. Search configuration catalog changes are validated against parameter schemas before activation.
3. Sensitive tokens are never printed in logs or exposed in administrative DTO responses.

## 4. Configuration Handover Verdict
* **Status**: **PASS**


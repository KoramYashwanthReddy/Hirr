# MODULE 03: ENVIRONMENT VARIABLES SPECIFICATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Environment Variable Reference

The table below lists all canonical environment variables governing the search service infrastructure and operational runtime:

| Variable Name | Default Value | Production Example | Classification | Description |
| :--- | :--- | :--- | :--- | :--- |
| `SEARCH_SERVICE_PORT` | `8088` | `8088` | Operational | HTTP listening port for the search microservice |
| `SPRING_PROFILES_ACTIVE` | *(empty)* | `prod` | Operational | Active Spring profile (`test`, `dev`, `prod`) |
| `OPENSEARCH_ENABLED` | `false` | `true` | Feature Toggle | Toggles OpenSearch Java 2.x cluster client connection |
| `OPENSEARCH_HOSTS` | `http://localhost:9200` | `http://opensearch-services:9200` | Networking | Comma-delimited list of OpenSearch HTTP REST endpoints |
| `OPENSEARCH_CONNECT_TIMEOUT_MS` | `3000` | `3000` | Performance | Timeout in milliseconds for TCP connection establishment |
| `OPENSEARCH_SOCKET_TIMEOUT_MS` | `5000` | `5000` | Performance | Timeout in milliseconds for query response socket reads |
| `OPENSEARCH_MAX_CONNECTIONS` | `50` | `100` | Performance | Maximum pooled HTTP connections to the OpenSearch cluster |
| `OPENSEARCH_MAX_CONNECTIONS_PER_ROUTE` | `25` | `50` | Performance | Maximum pooled connections allocated per individual cluster node |
| `OPENSEARCH_USERNAME` | *(empty)* | `hyrrapp_search_app` | Secret | Basic authentication username for OpenSearch cluster |
| `OPENSEARCH_PASSWORD` | *(empty)* | `[SECRET_VALUE]` | Secret | Basic authentication password for OpenSearch cluster |
| `OPENSEARCH_TLS_ENABLED` | `false` | `true` | Security | Enables TLS/SSL verification for OpenSearch HTTP client |
| `SPRING_DATASOURCE_URL` | *(empty / in-memory)* | `jdbc:postgresql://postgres-services:5432/hyrrapp_services` | Networking | JDBC URL for search relational projection storage |
| `SPRING_DATASOURCE_USERNAME` | `postgres` | `hyrrapp_search_user` | Secret | Relational database username |
| `SPRING_DATASOURCE_PASSWORD` | *(empty)* | `[SECRET_VALUE]` | Secret | Relational database password |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `localhost:9094` | `kafka-services:9092` | Networking | Kafka broker addresses for event ingestion |
| `SPRING_DATA_REDIS_HOST` | `localhost` | `redis-services` | Networking | Hostname for Redis cache tier |
| `SPRING_DATA_REDIS_PORT` | `6380` | `6379` | Networking | Port for Redis cache tier |
| `JWT_SECRET` | *(HMAC-SHA256 dev key)* | `[SECRET_BASE64_KEY]` | Secret | Secret key for validating incoming user bearer JWTs |
| `INTERNAL_SERVICE_KEY` | *(dev key)* | `[INTERNAL_SHARED_KEY]` | Secret | Shared secret for inter-service Gateway-to-Search authentication |
| `GATEWAY_SERVICE_URL` | `http://localhost:8080` | `http://hyrrapp-gateway:8080` | Networking | Base URL for Edge Gateway |
| `JOBS_SERVICE_URL` | `http://localhost:8081` | `http://hyrrapp-core-backend:8081` | Networking | Base URL for Core Jobs service |

---

## 2. Validation & Security Rules

1. **Secret Masking**: All secrets (`OPENSEARCH_PASSWORD`, `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET`, `INTERNAL_SERVICE_KEY`) must never be printed to stdout, logged in Actuator metrics, or recorded in plain text repository files.
2. **Fallback Safety**: If any optional secret is missing in non-production environments, the system defaults to safe local dummy keys or disabled states rather than throwing hard startup crashes.
3. **Environment Template**: A standardized `.env.example` is maintained in the repository root to document expected variables without publishing sensitive credentials.


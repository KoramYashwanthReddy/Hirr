# Hirr Unified Search Platform (HUSP) — Module 02: Implementation Handoff

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_IMPLEMENTATION_HANDOFF.md`

---

## 2. Handoff Purpose & Target Module

This document provides actionable technical specifications and implementation guidelines for engineers beginning **Module 03: Search Infrastructure and Environment Configuration**.

Module 02 has officially completed the architectural blueprint, service boundaries, data ownership contracts, and security threat models. Module 03 must now establish the physical OpenSearch infrastructure and integrate the official OpenSearch Java client into `services/hyrrapp-search-service`.

---

## 3. Module 03 Execution Blueprint

### 3.1 Primary Objectives for Module 03
1. Provision **OpenSearch 2.x** in `docker-compose.microservices.yml` on port 9200.
2. Add the official **OpenSearch Java Client SDK** to `services/hyrrapp-search-service/pom.xml`.
3. Configure `OpenSearchClient` Spring bean with connection pooling and timeouts.
4. Integrate OpenSearch cluster health verification into Spring Boot Actuator readiness probe.
5. Verify cluster connectivity, client ping, and automated test execution.

---

### 3.2 Technical Implementation Steps for Module 03

#### Step 1: Add OpenSearch Java SDK to `services/hyrrapp-search-service/pom.xml`
Add the following dependencies to the search microservice POM:
```xml
<!-- OpenSearch Java Client -->
<dependency>
    <groupId>org.opensearch.client</groupId>
    <artifactId>opensearch-java</artifactId>
    <version>2.13.0</version>
</dependency>
<dependency>
    <groupId>org.apache.httpcomponents.client5</groupId>
    <artifactId>httpclient5</artifactId>
    <version>5.3.1</version>
</dependency>
```

#### Step 2: Provision OpenSearch Container in `docker-compose.microservices.yml`
Add the single-node developer OpenSearch container:
```yaml
  opensearch-services:
    image: opensearchproject/opensearch:2.13.0
    container_name: hyrrapp-services-opensearch
    networks:
      - hyrrapp-ms-net
    environment:
      - cluster.name=hyrrapp-search-cluster
      - node.name=hyrrapp-search-node-1
      - discovery.type=single-node
      - bootstrap.memory_lock=true
      - "OPENSEARCH_JAVA_OPTS=-Xms512m -Xmx512m"
      - "DISABLE_SECURITY_PLUGIN=true" # Local development mode
      - "DISABLE_INSTALL_DEMO_CONFIG=true"
    ulimits:
      memlock:
        soft: -1
        hard: -1
      nofile:
        soft: 65536
        hard: 65536
    ports:
      - "127.0.0.1:9200:9200"
      - "127.0.0.1:9600:9600"
    volumes:
      - hyrrapp_services_osdata:/usr/share/opensearch/data
    healthcheck:
      test: ["CMD-SHELL", "curl -s http://localhost:9200/_cluster/health | grep -q 'cluster_name'"]
      interval: 15s
      timeout: 10s
      retries: 5
      start_period: 30s
    restart: unless-stopped
```

#### Step 3: Implement `OpenSearchConfig.java` in Search Service
Create `com.hyrrapp.search.config.OpenSearchConfig`:
* Exposes `OpenSearchClient` bean using `ApacheHttpClient5Transport`.
* Reads connection properties from `application.yaml`:
  ```yaml
  hyrrapp:
    search:
      opensearch:
        hosts: ${OPENSEARCH_HOSTS:http://localhost:9200}
        connect-timeout-ms: 3000
        socket-timeout-ms: 5000
        max-connections: 100
        max-connections-per-route: 30
  ```

#### Step 4: Implement OpenSearch Health Indicator
Create `com.hyrrapp.search.observability.OpenSearchHealthIndicator`:
* Injected into Spring Boot Actuator readiness probe.
* Calls `openSearchClient.cluster().health()`.
* Returns `Health.up()` if status is `GREEN` or `YELLOW`.

---

### 3.3 Verification Commands for Module 03

To certify Module 03 completion, execute the following commands:
1. **Compilation Check**:
   `.\mvnw.cmd compile -f services/hyrrapp-search-service/pom.xml`
2. **Container Launch**:
   `docker-compose -f docker-compose.microservices.yml up -d opensearch-services`
3. **Cluster Health Verification**:
   `curl -s http://127.0.0.1:9200/_cluster/health`
4. **Integration Test Suite**:
   `.\mvnw.cmd test -f services/hyrrapp-search-service/pom.xml`

---

## 4. Architectural Guardrails for Module 03
* **No Premature Index Mappings**: Do not define index mappings or document schemas during Module 03; that belongs to Module 15 and 16.
* **No Kafka Consumer Logic**: Do not wire Kafka consumers in Module 03; that belongs to Module 08 and 09.
* **Preserve Invariants**: Ensure the `LocalProjectionSearchEngine` fallback remains fully functional when OpenSearch is offline.


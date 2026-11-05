# Actuator Exposure & Endpoint Security Policy

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 08 of 50 — Service Runtime Template & Health Contracts  
**Policy Type:** Platform Security & DevSecOps Standards  

---

## 1. Objective & Threat Model

Spring Boot Actuator provides deep operational visibility into the running JVM, but if misconfigured or exposed indiscriminately to the public internet, it introduces severe security vulnerabilities including:
1. **Remote Code Execution (RCE):** Through unsafe heap dumps, JMX endpoints, or actuator reload endpoints.
2. **Credential Theft:** Through unauthenticated access to `/actuator/env` or `/actuator/configprops`.
3. **Application State Manipulation:** Through exposed `/actuator/shutdown`, `/actuator/restart`, or loggers modification.
4. **Internal Network Reconnaissance:** Through detailed dependency health traces.

This policy defines the mandatory exposure limits, network perimeter controls, and authentication requirements for all HirrApp services.

---

## 2. Permitted vs. Prohibited Actuator Endpoints

### 2.1 Permitted Actuator Endpoints
Only the following endpoints are permitted to be included in web exposure:
* `health`: System operational status and container liveness/readiness probes.
* `info`: Build and service version metadata.
* `metrics`: JVM and application performance counters for internal Prometheus scraping.

### 2.2 Strictly Prohibited Endpoints
The following endpoints must NEVER be exposed over HTTP:
* `*` (Wildcard exposure is strictly forbidden).
* `env`: Prohibited (exposes environment variables and JVM system properties).
* `configprops`: Prohibited (exposes `@ConfigurationProperties` beans).
* `heapdump`: Prohibited (dumps entire JVM memory containing passwords and encryption keys).
* `threaddump`: Prohibited over public routes.
* `beans`: Prohibited (discloses internal Spring bean dependency graphs).
* `shutdown`: Prohibited over HTTP (shutdown must occur via OS signals).
* `restart`: Prohibited over HTTP.

### 2.3 Verification via Automated Test
Enforced and verified by `ServiceRuntimeAndHealthContractsTest$RuntimeConfigurationTests.testActuatorEndpointExposureRestricted()`.

---

## 3. Environment-Specific Actuator Configurations

### 3.1 Local Development Profile (`dev`, `local`)
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: always
      probes:
        enabled: true
```

### 3.2 Production Profile (`prod`)
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: when_authorized
      roles: "ADMIN,SUPER_ADMIN"
      group:
        liveness:
          include: livenessState
        readiness:
          include: readinessState,db
      probes:
        enabled: true
```

---

## 4. Edge Gateway Protection & Routing Boundaries

1. **Edge Gateway Blocklist:** The HirrApp Edge Gateway (`hyrrapp-gateway`) only forwards paths starting with `/api/**`. Actuator endpoints on downstream microservices (`http://<service>:port/actuator/**`) are located strictly on internal container networks (`hyrrapp-net`) and are not routable from external clients.
2. **Gateway's Own Actuator:** The Edge Gateway's `/actuator/health` endpoint exposes high-level status only, protected by `show-details: when_authorized` in production.
3. **Internal Probes:** Kubernetes kubelet and internal load balancers query container port 8080/8082/8083 directly over the cluster private network.

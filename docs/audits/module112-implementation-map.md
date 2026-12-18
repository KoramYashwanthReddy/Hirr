# Module 112 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/container-orchestration-service-networking-catalog.json`
```json
{
  "module": "MODULE_112_CONTAINER_ORCHESTRATION_SERVICE_NETWORKING",
  "phase": "PHASE_23_DELIVERY_INTEGRATION_MIGRATION",
  "title": "Container Orchestration, Service Networking & Environment Promotion",
  "version": "1.0.0",
  "domains": [
    {
      "domainKey": "CONTAINER_IMAGE_ENGINEERING",
      "name": "Container Image Engineering & Security Hardening",
      "description": "Constructs minimal, hardened multi-stage container images using Eclipse Temurin Java 21 JRE, non-root user (10001:10001), zero baked-in secrets, and cryptographic digest traceability."
    },
    {
      "domainKey": "RUNTIME_CONFIGURATION_GOVERNANCE",
      "name": "Runtime Configuration & Secret Governance",
      "description": "Manages externalized environment configuration across development, staging, and production profiles with startup validation and zero credential exposure."
    },
    {
      "domainKey": "SERVICE_NETWORKING_ISOLATION",
      "name": "Service Networking & Private Boundary Isolation",
      "description": "Enforces private bridge networks, network security policies, egress controls, database and Redis isolation, and TLS-encrypted communication boundaries."
    },
    {
      "domainKey": "HEALTH_PROBES_GRACEFUL_LIFECYCLE",
      "name": "Health Probes & Graceful Lifecycle Management",
      "description": "Configures decoupled liveness and readiness actuator probes, startup validation, 30s graceful shutdown draining, and process signal handling."
    },
    {
      "domainKey": "ENVIRONMENT_PROMOTION_ENGINE",
      "name": "Environment Promotion Engine & Release Governance",
      "description": "Orchestrates promotion of identical immutable artifacts from Development to Staging and Production with multi-person approval gates and rollback references."
    },
    {
      "domainKey": "CONTAINER_RESOURCE_RELIABILITY",
      "name": "Container Resource Governance & Reliability",
      "description": "Enforces container-aware JVM ergonomics (MaxRAMPercentage, UseContainerSupport), CPU/memory limits, connection pool capacities, and OOM prevention."
    },
    {
      "domainKey": "SRE_ORCHESTRATION_OPERATIONS_CONSOLE",
      "name": "SRE Container Orchestration & Promotion Console",
      "description": "Provides an administrative dashboard for monitoring container service topology, network boundaries, environment promotion workflows, and emergency rollback."
    }
  ],
  "invariants": [
    {
      "id": "INV-ORCH-01",
      "name": "Immutable Container Image Provenance",
      "description": "Containers deployed across environments must reference the exact validated build artifact digest (SHA-256) produced by the CI/CD pipeline without rebuilding between stages."
    },
    {
      "id": "INV-ORCH-02",
      "name": "Least-Privilege Non-Root Execution",
      "description": "All containerized application processes must execute under a non-root UID/GID (10001:10001) with dropped Linux capabilities and disabled privilege escalation."
    },
    {
      "id": "INV-ORCH-03",
      "name": "Strict Network Isolation & Private Boundaries",
      "description": "Internal stateful dependencies (PostgreSQL, Redis) must reside on isolated container networks with no public host exposure; only API gateway / reverse-proxy ports may be ingress-accessible."
    },
    {
      "id": "INV-ORCH-04",
      "name": "Decoupled Liveness & Readiness Probes",
      "description": "Liveness probes monitor process responsiveness (/actuator/health/liveness) without cascading restarts during transient dependency degradation; Readiness probes gate incoming traffic based on database and essential dependency connectivity (/actuator/health/readiness)."
    },
    {
      "id": "INV-ORCH-05",
      "name": "Environment-Separated Externalized Configuration",
      "description": "Production secrets and environment-specific values must never be baked into container layers or committed files; configuration is injected dynamically via platform environment variables or secret mounts."
    },
    {
      "id": "INV-ORCH-06",
      "name": "Multi-Person Production Promotion Gate",
      "description": "Environment promotions targeting Production require two-person separation of duties: the promotion initiator cannot self-approve the production release; unapproved promotions are blocked."
    },
    {
      "id": "INV-ORCH-07",
      "name": "Auditor Zero-Mutation Guard",
      "description": "Compliance and security auditors have read-only access to cluster configurations, network policies, and promotion histories, but are strictly prohibited from mutating deployment or promotion states."
    },
    {
      "id": "INV-ORCH-08",
      "name": "Graceful Termination & Bounded Rollback",
      "description": "Container shutdown must respect application drain timeouts (30s) to flush in-flight transactions and background tasks; promotions must retain a validated previous image reference enabling immediate atomic rollback."
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_26__container_orchestration_service_networking.sql` (tables: support_orchestration_clusters, support_container_services, support_network_policies, support_environment_promotions)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/common/orchestration/controller/SupportContainerOrchestrationController.java`
  - Endpoints: /api/v1/support/orchestration/api/v1/support/orchestration, /api/v1/support/orchestration/catalog, /api/v1/support/orchestration/dashboard/summary, /api/v1/support/orchestration/clusters, /api/v1/support/orchestration/clusters/{clusterId}, /api/v1/support/orchestration/services, /api/v1/support/orchestration/services/{serviceId}, /api/v1/support/orchestration/network-policies, /api/v1/support/orchestration/network-policies/{policyId}, /api/v1/support/orchestration/promotions, /api/v1/support/orchestration/promotions/trigger, /api/v1/support/orchestration/promotions/{promotionId}/approve, /api/v1/support/orchestration/promotions/rollback
  - Methods: getCatalog, getDashboardSummary, listClusters, getCluster, listServices, getService, createService, updateService, listNetworkPolicies, getNetworkPolicy, createNetworkPolicy, updateNetworkPolicy, listPromotions, triggerPromotion, approvePromotion, rollbackPromotion
- `src/main/java/com/hyrrapp/common/orchestration/dto/ApprovePromotionRequest.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/ContainerServiceDto.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/CreateContainerServiceRequest.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/CreateNetworkPolicyRequest.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/EnvironmentPromotionDto.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/NetworkPolicyDto.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/OrchestrationCatalogDto.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/OrchestrationClusterDto.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/OrchestrationDashboardSummaryDto.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/TriggerPromotionRequest.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/UpdateContainerServiceRequest.java`
- `src/main/java/com/hyrrapp/common/orchestration/dto/UpdateNetworkPolicyRequest.java`
- `src/main/java/com/hyrrapp/common/orchestration/entity/SupportContainerServiceEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/common/orchestration/entity/SupportEnvironmentPromotionEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/common/orchestration/entity/SupportNetworkPolicyEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/common/orchestration/entity/SupportOrchestrationClusterEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/common/orchestration/repository/SupportContainerServiceRepository.java`
- `src/main/java/com/hyrrapp/common/orchestration/repository/SupportEnvironmentPromotionRepository.java`
- `src/main/java/com/hyrrapp/common/orchestration/repository/SupportNetworkPolicyRepository.java`
- `src/main/java/com/hyrrapp/common/orchestration/repository/SupportOrchestrationClusterRepository.java`
- `src/main/java/com/hyrrapp/common/orchestration/service/SupportContainerOrchestrationService.java`
- `src/main/java/com/hyrrapp/common/orchestration/service/impl/SupportContainerOrchestrationServiceImpl.java`
  - Methods: getCatalog, getDashboardSummary, listClusters, getCluster, listServices, getService, createService, updateService, listNetworkPolicies, getNetworkPolicy, createNetworkPolicy, updateNetworkPolicy, listPromotions, triggerPromotion, approvePromotion, rollbackPromotion
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies

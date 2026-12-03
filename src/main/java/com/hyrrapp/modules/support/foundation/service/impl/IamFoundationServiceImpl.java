package com.hyrrapp.modules.support.foundation.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.foundation.dto.IamFoundationDtos;
import com.hyrrapp.modules.support.foundation.entity.IamFoundationEvidenceEntity;
import com.hyrrapp.modules.support.foundation.repository.IamFoundationEvidenceRepository;
import com.hyrrapp.modules.support.foundation.service.IamFoundationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IamFoundationServiceImpl implements IamFoundationService {

    private static final String ARCHITECTURE = "HYBRID_MODULAR_MONOLITH_WITH_TARGETED_SERVICE_EXTRACTION";
    private static final String MIGRATION_BASELINE = "core Flyway V1 baseline; current migration state runtime-unverified";

    private final Environment environment;
    private final ObjectProvider<BuildProperties> buildProperties;
    private final IamFoundationEvidenceRepository evidenceRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public IamFoundationDtos.FoundationSummary getSummary() {
        return evaluate(false, "system-read");
    }

    @Override
    @Transactional(readOnly = true)
    public List<IamFoundationDtos.ServiceObservation> getTopology() {
        return buildTopology();
    }

    @Override
    @Transactional(readOnly = true)
    public List<IamFoundationDtos.AuthorityObservation> getAuthorities() {
        return buildAuthorities();
    }

    @Override
    @Transactional(readOnly = true)
    public List<IamFoundationDtos.Evidence> getEvidence() {
        return evidenceRepository.findTop100ByOrderByVerifiedAtDesc().stream().map(this::toEvidence).toList();
    }

    @Override
    @Transactional
    public IamFoundationDtos.FoundationSummary verify(String verifiedBy, IamFoundationDtos.VerificationRequest request) {
        String actor = verifiedBy == null || verifiedBy.isBlank() ? "authenticated-operator" : verifiedBy;
        IamFoundationDtos.FoundationSummary summary = evaluate(true, actor);
        persistEvidence("BASELINE", "application", summary.baseline().applicationName(),
                summary.baseline().verificationStatus(), "trusted build/environment metadata", summary.baseline(), actor);
        for (IamFoundationDtos.ServiceObservation service : summary.services()) {
            persistEvidence("TOPOLOGY", "service", service.serviceId(), service.verificationStatus(),
                    "allowlisted service catalog and current Spring environment", service, actor);
        }
        for (IamFoundationDtos.AuthorityObservation authority : summary.authorities()) {
            persistEvidence("AUTHORITY", "authority", authority.authorityId(), authority.verificationStatus(),
                    authority.source(), authority, actor);
        }
        return evaluate(false, actor);
    }

    private IamFoundationDtos.FoundationSummary evaluate(boolean verification, String actor) {
        Instant now = Instant.now();
        IamFoundationDtos.Baseline baseline = buildBaseline(now);
        List<IamFoundationDtos.ServiceObservation> services = buildTopology();
        List<IamFoundationDtos.AuthorityObservation> authorities = buildAuthorities();
        List<String> conflicts = findConflicts(authorities);
        String readiness = conflicts.isEmpty() && services.stream().noneMatch(s -> "CONFLICT".equals(s.observationStatus()))
                ? "CONDITIONAL_GO" : "NO_GO";
        String reason = readiness.equals("CONDITIONAL_GO")
                ? "Foundation evidence is available, but distributed runtime and authority parity remain unverified."
                : "Authority or topology conflicts require remediation before foundation readiness can proceed.";
        if (verification && requestReason(actor) != null) {
            reason += " Verification requested by authenticated operator.";
        }
        return new IamFoundationDtos.FoundationSummary(
                baseline,
                services,
                authorities,
                conflicts,
                readiness,
                reason,
                now,
                evidenceRepository.count());
    }

    private String requestReason(String actor) {
        return actor;
    }

    private IamFoundationDtos.Baseline buildBaseline(Instant capturedAt) {
        BuildProperties build = buildProperties.getIfAvailable();
        String version = build == null ? "UNKNOWN" : safe(build.getVersion());
        String branch = firstConfigured("GIT_BRANCH", "CI_COMMIT_REF_NAME");
        String commit = firstConfigured("GIT_COMMIT", "GIT_COMMIT_SHA", "CI_COMMIT_SHA");
        String[] active = environment.getActiveProfiles();
        List<String> activeProfiles = active.length == 0 ? List.of("default") : List.of(active);
        return new IamFoundationDtos.Baseline(
                safe(environment.getProperty("spring.application.name", "hyrrapp")),
                version,
                branch,
                commit,
                activeProfiles.get(0),
                activeProfiles,
                ARCHITECTURE,
                MIGRATION_BASELINE,
                capturedAt,
                "IMPLEMENTED_BUT_UNVERIFIED");
    }

    private List<IamFoundationDtos.ServiceObservation> buildTopology() {
        List<ServiceDefinition> definitions = List.of(
                new ServiceDefinition("core-backend", "Core modular monolith", "core", "core", "PostgreSQL core schema"),
                new ServiceDefinition("hyrrapp-gateway", "API Gateway", "edge", "microservices", "none"),
                new ServiceDefinition("hyrrapp-identity-service", "Identity Service", "identity", "microservices", "identity-owned schema"),
                new ServiceDefinition("hyrrapp-company-service", "Company Service", "company", "microservices", "company-owned schema"),
                new ServiceDefinition("hyrrapp-governance-service", "Governance Service", "governance", "microservices", "governance-owned schema"),
                new ServiceDefinition("hyrrapp-billing-service", "Billing Service", "billing", "microservices", "billing-owned schema"),
                new ServiceDefinition("hyrrapp-notification-service", "Notification Service", "notification", "microservices", "notification-owned schema"),
                new ServiceDefinition("hyrrapp-jobs-service", "Jobs Service", "jobs", "microservices", "jobs-owned schema"),
                new ServiceDefinition("hyrrapp-applications-service", "Applications Service", "applications", "microservices", "applications-owned schema"),
                new ServiceDefinition("hyrrapp-interview-service", "Interview Service", "interview", "microservices", "interview-owned schema"),
                new ServiceDefinition("hyrrapp-messaging-service", "Messaging Service", "messaging", "microservices", "messaging-owned schema"),
                new ServiceDefinition("hyrrapp-search-service", "Search Service", "search", "microservices", "search-owned schema"),
                new ServiceDefinition("hyrrapp-profile-service", "Profile Service", "profile", "microservices", "profile-owned schema"),
                new ServiceDefinition("hyrrapp-recommendation-service", "Recommendation Service", "recommendation", "microservices", "recommendation-owned schema"),
                new ServiceDefinition("hyrrapp-social-service", "Social Service", "social", "microservices", "social-owned schema"));

        return definitions.stream().map(definition -> {
            boolean current = definition.id().equals(environment.getProperty("spring.application.name", "hyrrapp"))
                    || (definition.id().equals("core-backend") && "hyrrapp".equals(environment.getProperty("spring.application.name", "hyrrapp")));
            boolean configured = environment.getProperty("hyrrapp.services.endpoints." + definition.id() + ".base-url") != null;
            return new IamFoundationDtos.ServiceObservation(
                    definition.id(), definition.name(), definition.owner(), definition.profile(),
                    current ? "RUNTIME_OBSERVED_CURRENT_APPLICATION" : configured ? "DECLARED_CONFIGURED_NOT_PROBED" : "DECLARED_NOT_CONFIGURED",
                    definition.id().contains("identity") || definition.id().contains("gateway") ? "JWT_OR_INTERNAL_SERVICE_AUTH" : "SERVICE_LOCAL_AUTH_REQUIRES_PARITY_CHECK",
                    "LOCAL_SERVICE_ENFORCEMENT_REQUIRES_PARITY_CHECK",
                    "INTERNAL_TENANT_CONTEXT_OR_LOGICAL_TENANT_ID",
                    definition.database(), configured || current, current ? "IMPLEMENTED_BUT_UNVERIFIED" : "UNVERIFIED");
        }).toList();
    }

    private List<IamFoundationDtos.AuthorityObservation> buildAuthorities() {
        return List.of(
                new IamFoundationDtos.AuthorityObservation("core-user-auth", "IDENTITY", "modules.auth", "src/main/java/com/hyrrapp/modules/auth", "GLOBAL", "IMPLEMENTED_BUT_UNVERIFIED", "Core authentication controllers, JWT filter, sessions and refresh credentials."),
                new IamFoundationDtos.AuthorityObservation("identity-service-auth", "IDENTITY", "hyrrapp-identity-service", "services/hyrrapp-identity-service", "GLOBAL", "IMPLEMENTED_BUT_UNVERIFIED", "Extracted identity service has separate filters, provider, principal and persistence."),
                new IamFoundationDtos.AuthorityObservation("core-security-config", "AUTHENTICATION_AUTHORIZATION", "com.hyrrapp.config.SecurityConfig", "src/main/java/com/hyrrapp/config/SecurityConfig.java", "GLOBAL", "IMPLEMENTED_BUT_UNVERIFIED", "HTTP matchers, JWT, internal service, tenant and method security wiring."),
                new IamFoundationDtos.AuthorityObservation("tenant-context", "TENANT", "common.tenant", "src/main/java/com/hyrrapp/common/tenant/TenantContextFilter.java", "COMPANY", "IMPLEMENTED_BUT_UNVERIFIED", "Tenant context is resolved and validated after authentication."),
                new IamFoundationDtos.AuthorityObservation("company-membership", "MEMBERSHIP", "modules.company", "src/main/java/com/hyrrapp/modules/company", "COMPANY", "IMPLEMENTED_BUT_UNVERIFIED", "Company and membership ownership must be reconciled with service-local models."),
                new IamFoundationDtos.AuthorityObservation("support-permissions", "PERMISSION", "modules.support.authorization", "src/main/java/com/hyrrapp/modules/support/authorization", "GLOBAL,COMPANY,TEAM", "IMPLEMENTED_BUT_UNVERIFIED", "Support permission catalog and evaluator."),
                new IamFoundationDtos.AuthorityObservation("billing-permissions", "PERMISSION", "modules.billing.permission", "src/main/java/com/hyrrapp/modules/billing/permission", "COMPANY", "IMPLEMENTED_BUT_UNVERIFIED", "Billing delegated permissions and high-risk flags."),
                new IamFoundationDtos.AuthorityObservation("billing-entitlements", "ENTITLEMENT", "billing", "src/main/java/com/hyrrapp/modules/billing and services/hyrrapp-billing-service", "COMPANY", "IMPLEMENTED_BUT_UNVERIFIED", "Subscription and quota ownership requires runtime source-of-truth verification."),
                new IamFoundationDtos.AuthorityObservation("iam-audit-ledger", "AUDIT", "common.audit/database", "src/main/resources/db/migration/V1_4__iam_audit_ledger.sql", "GLOBAL,COMPANY", "IMPLEMENTED_BUT_UNVERIFIED", "Tamper-evident audit schema exists; write/runtime integrity not verified."));
    }

    private List<String> findConflicts(List<IamFoundationDtos.AuthorityObservation> authorities) {
        Set<String> conflicts = new LinkedHashSet<>();
        long identityAuthorities = authorities.stream().filter(a -> "IDENTITY".equals(a.authorityType())).count();
        if (identityAuthorities > 1) conflicts.add("AUTH-IDENTITY-MULTIPLE-AUTHORITIES");
        conflicts.add("AUTH-DISTRIBUTED-JWT-PARITY-UNVERIFIED");
        conflicts.add("AUTH-TENANT-RUNTIME-PARITY-UNVERIFIED");
        return new ArrayList<>(conflicts);
    }

    private void persistEvidence(String type, String subjectType, String subjectId, String status,
                                 String source, Object details, String verifiedBy) {
        try {
            String detailsJson = objectMapper.writeValueAsString(details);
            IamFoundationEvidenceEntity entity = IamFoundationEvidenceEntity.builder()
                    .evidenceId("iam-foundation-" + UUID.randomUUID())
                    .evidenceType(type)
                    .subjectType(subjectType)
                    .subjectId(subjectId)
                    .verificationStatus(status)
                    .source(source)
                    .sanitizedSummary(type + " evidence for " + subjectId + "; secrets and raw credentials excluded")
                    .detailsJson(detailsJson)
                    .verifiedBy(verifiedBy)
                    .verifiedAt(Instant.now())
                    .createdAt(Instant.now())
                    .build();
            evidenceRepository.save(entity);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize sanitized IAM foundation evidence", exception);
        }
    }

    private IamFoundationDtos.Evidence toEvidence(IamFoundationEvidenceEntity entity) {
        return new IamFoundationDtos.Evidence(entity.getEvidenceId(), entity.getEvidenceType(), entity.getSubjectType(),
                entity.getSubjectId(), entity.getVerificationStatus(), entity.getSource(), entity.getSanitizedSummary(),
                entity.getDetailsJson(), entity.getVerifiedBy(), entity.getVerifiedAt());
    }

    private String firstConfigured(String... keys) {
        return Arrays.stream(keys).map(environment::getProperty).filter(value -> value != null && !value.isBlank()).findFirst().orElse("UNKNOWN");
    }

    private String safe(String value) {
        return value == null || value.isBlank() ? "UNKNOWN" : value;
    }

    private record ServiceDefinition(String id, String name, String owner, String profile, String database) {
    }
}

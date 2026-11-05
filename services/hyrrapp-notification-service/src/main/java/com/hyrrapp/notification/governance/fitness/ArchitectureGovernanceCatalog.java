package com.hyrrapp.notification.governance.fitness;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class ArchitectureGovernanceCatalog {

    private final List<ArchitectureFitnessRule> rules = new ArrayList<>();

    public ArchitectureGovernanceCatalog() {
        initCatalog();
    }

    private void initCatalog() {
        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-DEP-001")
                .name("Package Layering & Permitted Dependency Direction")
                .category(FitnessRuleCategory.DEPENDENCY_BOUNDARY)
                .severity(FitnessRuleSeverity.CRITICAL)
                .description("Controllers may depend on services and DTOs; domain entities must never depend on controllers or web infrastructure.")
                .remediationGuidance("Refactor reverse dependencies to adhere to strict outward-inward layering.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(false)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-DEP-002")
                .name("Prohibited Monolith Package Coupling")
                .category(FitnessRuleCategory.DEPENDENCY_BOUNDARY)
                .severity(FitnessRuleSeverity.CRITICAL)
                .description("Standalone microservices must not import classes from com.careertrack or com.hyrrapp.modules.*.")
                .remediationGuidance("Replace monolithic imports with public contracts in hyrrapp-common or REST/Event clients.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(false)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-DEP-003")
                .name("Shared Contracts Zero-Persistence Invariant")
                .category(FitnessRuleCategory.DEPENDENCY_BOUNDARY)
                .severity(FitnessRuleSeverity.CRITICAL)
                .description("Shared contracts module (hyrrapp-common) must contain zero JPA entities, tables, or Spring Data repositories.")
                .remediationGuidance("Move persistent data models into owning service modules; retain only stateless DTOs/events in common.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(false)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-DATA-001")
                .name("Service-Owned Persistence & Repository Boundary")
                .category(FitnessRuleCategory.DATA_OWNERSHIP)
                .severity(FitnessRuleSeverity.HIGH)
                .description("Spring Data repositories must remain strictly package-private or accessible only within the service boundary.")
                .remediationGuidance("Encapsulate database queries behind domain service interfaces.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(true)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-DATA-002")
                .name("Datastore Operational Port Invariant")
                .category(FitnessRuleCategory.DATA_OWNERSHIP)
                .severity(FitnessRuleSeverity.HIGH)
                .description("PostgreSQL operational datastores must operate strictly on standard port 5432.")
                .remediationGuidance("Standardize datasource connection URLs across environments.")
                .enforcementStage("UNIT_TEST")
                .waiverPermitted(true)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-CON-001")
                .name("Public API Interface Typing & DTO Integrity")
                .category(FitnessRuleCategory.CONTRACT_COMPATIBILITY)
                .severity(FitnessRuleSeverity.HIGH)
                .description("REST controllers must return explicit DTOs or ApiResponse envelopes, never leaking internal persistence entities.")
                .remediationGuidance("Map JPA entities to dedicated response DTOs prior to returning from controller endpoints.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(true)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-CON-002")
                .name("Event Contract Metadata & Correlation Invariant")
                .category(FitnessRuleCategory.CONTRACT_COMPATIBILITY)
                .severity(FitnessRuleSeverity.HIGH)
                .description("Domain events must carry mandatory correlation ID, tenant ID, and event versioning metadata.")
                .remediationGuidance("Extend base domain event contract or include standard correlation headers.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(true)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-SEC-001")
                .name("Administrative Perimeter Gating & RBAC")
                .category(FitnessRuleCategory.SECURITY_ISOLATION)
                .severity(FitnessRuleSeverity.CRITICAL)
                .description("All endpoints under /api/admin/** must be protected with @PreAuthorize or explicit SecurityFilterChain role matchers.")
                .remediationGuidance("Annotate administrative controllers with @PreAuthorize('hasAnyRole(...)').")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(false)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-SEC-002")
                .name("Tenant Context Propagation & Isolation")
                .category(FitnessRuleCategory.SECURITY_ISOLATION)
                .severity(FitnessRuleSeverity.CRITICAL)
                .description("Internal multi-tenant operations must validate and bind tenant context via InternalTenantContext.")
                .remediationGuidance("Verify tenant context binding in authentication filters and dispatch coordinators.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(false)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-SEC-003")
                .name("Secrets Masking & Hygiene Invariant")
                .category(FitnessRuleCategory.SECURITY_ISOLATION)
                .severity(FitnessRuleSeverity.CRITICAL)
                .description("Source code and configuration files must not contain unmasked plaintext credentials or private keys.")
                .remediationGuidance("Extract sensitive secrets to environment variables or secret vaults.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(false)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-REL-001")
                .name("Bounded Concurrency & Thread Pool Limits")
                .category(FitnessRuleCategory.RELIABILITY_OBSERVABILITY)
                .severity(FitnessRuleSeverity.HIGH)
                .description("Asynchronous worker thread pools must be explicitly bounded to prevent thread exhaustion.")
                .remediationGuidance("Configure maxPoolSize and queueCapacity on all TaskExecutor beans.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(true)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-REL-002")
                .name("Observability Tag Cardinality Bounding")
                .category(FitnessRuleCategory.RELIABILITY_OBSERVABILITY)
                .severity(FitnessRuleSeverity.MEDIUM)
                .description("Prometheus metric tags must never include unbounded user IDs, email addresses, or arbitrary exception messages.")
                .remediationGuidance("Sanitize metric tag values to bounded enumerations or classifications.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(true)
                .build());

        rules.add(ArchitectureFitnessRule.builder()
                .ruleId("ARCH-REL-003")
                .name("Redis Non-Destructive Invariant")
                .category(FitnessRuleCategory.RELIABILITY_OBSERVABILITY)
                .severity(FitnessRuleSeverity.CRITICAL)
                .description("Strict ban on Redis FLUSHALL and FLUSHDB commands in application code, scripts, and runbooks.")
                .remediationGuidance("Replace global flushes with namespace-scoped key scanning and deletion.")
                .enforcementStage("CI_MERGE_GATE")
                .waiverPermitted(false)
                .build());
    }

    public List<ArchitectureFitnessRule> getAllRules() {
        return Collections.unmodifiableList(rules);
    }

    public List<ArchitectureFitnessRule> getRulesByCategory(FitnessRuleCategory category) {
        return rules.stream()
                .filter(r -> r.category() == category)
                .toList();
    }

    public ArchitectureFitnessRule getRuleById(String ruleId) {
        return rules.stream()
                .filter(r -> r.ruleId().equalsIgnoreCase(ruleId))
                .findFirst()
                .orElse(null);
    }
}

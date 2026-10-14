package com.hyrrapp.modules.integration.governance.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.dto.CompliancePolicyDto;
import com.hyrrapp.modules.integration.governance.dto.CreateCompliancePolicyRequest;
import com.hyrrapp.modules.integration.governance.dto.RecordAuditEventRequest;
import com.hyrrapp.modules.integration.governance.dto.UpdateCompliancePolicyRequest;
import com.hyrrapp.modules.integration.governance.entity.IntegrationCompliancePolicy;
import com.hyrrapp.modules.integration.governance.model.CompliancePolicyCategory;
import com.hyrrapp.modules.integration.governance.model.CompliancePolicyStatus;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.repository.IntegrationCompliancePolicyRepository;
import com.hyrrapp.modules.integration.logs.util.IntegrationLogSanitizer;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationCompliancePolicyService {

    private final IntegrationCompliancePolicyRepository policyRepository;
    private final IntegrationGovernanceAuditService auditService;
    private final IntegrationAuthorizationService authorizationService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<CompliancePolicyDto> getPolicies(UserPrincipal principal, Long companyId) {
        boolean isSuperAdmin = isSuperAdmin(principal);
        Long targetCompanyId = resolveCompanyId(principal, companyId);
        return policyRepository.findAccessiblePolicies(isSuperAdmin, targetCompanyId)
                .stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public CompliancePolicyDto getPolicyById(UserPrincipal principal, Long id) {
        IntegrationCompliancePolicy policy = policyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance policy not found: " + id));

        boolean isSuperAdmin = isSuperAdmin(principal);
        Long userCompanyId = principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
        if (!isSuperAdmin && policy.getCompanyId() != null && !policy.getCompanyId().equals(userCompanyId)) {
            throw new AccessDeniedException("Unauthorized to access policy for company: " + policy.getCompanyId());
        }

        return toDto(policy);
    }

    @Transactional
    public CompliancePolicyDto createPolicy(UserPrincipal principal, CreateCompliancePolicyRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }

        validateRulesJson(req.getCategory(), req.getRulesJson());

        Long companyId = resolveCompanyId(principal, req.getCompanyId());
        String actor = principal != null ? principal.getUsername() : "SYSTEM";
        IntegrationScope scope = req.getScope() != null ? req.getScope() : (companyId != null ? IntegrationScope.COMPANY : IntegrationScope.PLATFORM);

        // Find existing version if any
        Optional<IntegrationCompliancePolicy> existingOpt = companyId != null
                ? policyRepository.findFirstByCategoryAndCompanyIdAndStatusOrderByVersionDesc(req.getCategory(), companyId, CompliancePolicyStatus.ACTIVE)
                : policyRepository.findFirstByCategoryAndCompanyIdIsNullAndStatusOrderByVersionDesc(req.getCategory(), CompliancePolicyStatus.ACTIVE);

        int nextVersion = existingOpt.map(p -> p.getVersion() + 1).orElse(1);

        IntegrationCompliancePolicy policy = IntegrationCompliancePolicy.builder()
                .companyId(companyId)
                .scope(scope)
                .category(req.getCategory())
                .policyName(IntegrationLogSanitizer.sanitize(req.getPolicyName()))
                .description(req.getDescription() != null ? IntegrationLogSanitizer.sanitize(req.getDescription()) : null)
                .rulesJson(req.getRulesJson())
                .version(nextVersion)
                .status(CompliancePolicyStatus.ACTIVE)
                .createdBy(actor)
                .activatedBy(actor)
                .activatedAt(LocalDateTime.now())
                .build();

        // Mark previous as superseded if replacing active
        existingOpt.ifPresent(p -> {
            p.setStatus(CompliancePolicyStatus.SUPERSEDED);
            policyRepository.save(p);
        });

        IntegrationCompliancePolicy saved = policyRepository.save(policy);

        // Audit policy creation
        auditService.recordEvent(RecordAuditEventRequest.builder()
                .eventType(GovernanceEventType.COMPLIANCE_POLICY_CREATED)
                .severity(GovernanceEventSeverity.INFO)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorEmail(actor)
                .companyId(companyId)
                .scope(scope)
                .resourceType("COMPLIANCE_POLICY")
                .resourceId(String.valueOf(saved.getId()))
                .actionSummary("Created and activated compliance policy: " + saved.getPolicyName() + " (v" + saved.getVersion() + ")")
                .build());

        return toDto(saved);
    }

    @Transactional
    public CompliancePolicyDto updatePolicy(UserPrincipal principal, Long id, UpdateCompliancePolicyRequest req) {
        IntegrationCompliancePolicy policy = policyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance policy not found: " + id));

        boolean isSuperAdmin = isSuperAdmin(principal);
        Long userCompanyId = principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
        if (!isSuperAdmin && policy.getCompanyId() != null && !policy.getCompanyId().equals(userCompanyId)) {
            throw new AccessDeniedException("Unauthorized to modify policy for company: " + policy.getCompanyId());
        }

        if (req.getRulesJson() != null) {
            validateRulesJson(policy.getCategory(), req.getRulesJson());
            policy.setRulesJson(req.getRulesJson());
        }
        if (req.getPolicyName() != null) {
            policy.setPolicyName(IntegrationLogSanitizer.sanitize(req.getPolicyName()));
        }
        if (req.getDescription() != null) {
            policy.setDescription(IntegrationLogSanitizer.sanitize(req.getDescription()));
        }
        if (req.getStatus() != null) {
            policy.setStatus(req.getStatus());
        }

        IntegrationCompliancePolicy saved = policyRepository.save(policy);

        String actor = principal != null ? principal.getUsername() : "SYSTEM";
        auditService.recordEvent(RecordAuditEventRequest.builder()
                .eventType(GovernanceEventType.COMPLIANCE_POLICY_UPDATED)
                .severity(GovernanceEventSeverity.INFO)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorEmail(actor)
                .companyId(policy.getCompanyId())
                .scope(policy.getScope())
                .resourceType("COMPLIANCE_POLICY")
                .resourceId(String.valueOf(saved.getId()))
                .actionSummary("Updated compliance policy: " + saved.getPolicyName())
                .build());

        return toDto(saved);
    }

    @Transactional
    public CompliancePolicyDto activatePolicy(UserPrincipal principal, Long id) {
        IntegrationCompliancePolicy policy = policyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance policy not found: " + id));

        boolean isSuperAdmin = isSuperAdmin(principal);
        Long userCompanyId = principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
        if (!isSuperAdmin && policy.getCompanyId() != null && !policy.getCompanyId().equals(userCompanyId)) {
            throw new AccessDeniedException("Unauthorized to activate policy for company: " + policy.getCompanyId());
        }

        String actor = principal != null ? principal.getUsername() : "SYSTEM";
        policy.setStatus(CompliancePolicyStatus.ACTIVE);
        policy.setActivatedBy(actor);
        policy.setActivatedAt(LocalDateTime.now());

        IntegrationCompliancePolicy saved = policyRepository.save(policy);

        auditService.recordEvent(RecordAuditEventRequest.builder()
                .eventType(GovernanceEventType.COMPLIANCE_POLICY_ACTIVATED)
                .severity(GovernanceEventSeverity.INFO)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorEmail(actor)
                .companyId(policy.getCompanyId())
                .scope(policy.getScope())
                .resourceType("COMPLIANCE_POLICY")
                .resourceId(String.valueOf(saved.getId()))
                .actionSummary("Activated compliance policy: " + saved.getPolicyName())
                .build());

        return toDto(saved);
    }

    private void validateRulesJson(CompliancePolicyCategory category, String rulesJson) {
        if (rulesJson == null || rulesJson.isBlank()) {
            throw new IllegalArgumentException("Rules JSON cannot be empty");
        }
        try {
            JsonNode root = objectMapper.readTree(rulesJson);
            if (!root.isObject()) {
                throw new IllegalArgumentException("Rules JSON must be a valid JSON object");
            }
            // Category-specific schema validation
            if (category == CompliancePolicyCategory.AUDIT_RETENTION) {
                if (root.has("retentionDays")) {
                    int days = root.get("retentionDays").asInt();
                    if (days < 30 || days > 2555) {
                        throw new IllegalArgumentException("Retention days must be between 30 and 2555");
                    }
                }
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid policy rules JSON: " + e.getMessage(), e);
        }
    }

    public CompliancePolicyDto toDto(IntegrationCompliancePolicy p) {
        return CompliancePolicyDto.builder()
                .id(p.getId())
                .companyId(p.getCompanyId())
                .scope(p.getScope())
                .category(p.getCategory())
                .policyName(p.getPolicyName())
                .description(p.getDescription())
                .rulesJson(p.getRulesJson())
                .version(p.getVersion())
                .status(p.getStatus())
                .createdBy(p.getCreatedBy())
                .activatedBy(p.getActivatedBy())
                .activatedAt(p.getActivatedAt())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }

    private boolean isSuperAdmin(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null &&
                principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }

    private Long resolveCompanyId(UserPrincipal principal, Long requestedCompanyId) {
        if (isSuperAdmin(principal)) {
            return requestedCompanyId;
        }
        return principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
    }
}

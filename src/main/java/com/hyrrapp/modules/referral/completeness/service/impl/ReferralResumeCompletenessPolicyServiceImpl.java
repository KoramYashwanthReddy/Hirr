package com.hyrrapp.modules.referral.completeness.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.*;
import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeCompletenessPolicyEntity;
import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeCompletenessPolicyVersionEntity;
import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyScope;
import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyStatus;
import com.hyrrapp.modules.referral.completeness.repository.ReferralResumeCompletenessPolicyRepository;
import com.hyrrapp.modules.referral.completeness.repository.ReferralResumeCompletenessPolicyVersionRepository;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessPolicyService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralResumeCompletenessPolicyServiceImpl implements ReferralResumeCompletenessPolicyService {

    private final ReferralResumeCompletenessPolicyRepository policyRepository;
    private final ReferralResumeCompletenessPolicyVersionRepository versionRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public CompletenessPolicyDto createPolicy(CreateCompletenessPolicyRequest request, UserPrincipal principal) {
        verifyAdminOrCompanyAdmin(principal, request.getCompanyId());

        if (policyRepository.existsByPolicyCode(request.getPolicyCode())) {
            throw new IllegalArgumentException("Policy code already exists: " + request.getPolicyCode());
        }

        String rulesJson = serializeRules(request.getRules());

        ReferralResumeCompletenessPolicyEntity entity = ReferralResumeCompletenessPolicyEntity.builder()
                .policyCode(request.getPolicyCode())
                .name(request.getName())
                .description(request.getDescription())
                .scope(request.getScope() != null ? request.getScope() : CompletenessPolicyScope.PLATFORM_DEFAULT)
                .companyId(request.getCompanyId())
                .jobId(request.getJobId())
                .campaignId(request.getCampaignId())
                .activeVersion(1)
                .status(CompletenessPolicyStatus.ACTIVE)
                .rulesConfig(rulesJson)
                .createdByUserId(principal != null ? principal.getId() : null)
                .build();

        ReferralResumeCompletenessPolicyEntity saved = policyRepository.save(entity);

        // Create version 1 snapshot
        ReferralResumeCompletenessPolicyVersionEntity version = ReferralResumeCompletenessPolicyVersionEntity.builder()
                .policyId(saved.getId())
                .versionNumber(1)
                .rulesConfig(rulesJson)
                .changeSummary("Initial policy creation")
                .createdByUserId(principal != null ? principal.getId() : null)
                .effectiveFrom(LocalDateTime.now())
                .build();
        versionRepository.save(version);

        log.info("Created referral resume completeness policy {} (version 1)", saved.getPolicyCode());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompletenessPolicyDto updatePolicy(Long policyId, UpdateCompletenessPolicyRequest request, UserPrincipal principal) {
        ReferralResumeCompletenessPolicyEntity entity = policyRepository.findById(policyId)
                .orElseThrow(() -> new ReferralNotFoundException("Completeness policy not found with id: " + policyId));

        verifyAdminOrCompanyAdmin(principal, entity.getCompanyId());

        boolean rulesUpdated = false;
        String newRulesJson = entity.getRulesConfig();

        if (request.getRules() != null && !request.getRules().isEmpty()) {
            newRulesJson = serializeRules(request.getRules());
            if (!newRulesJson.equals(entity.getRulesConfig())) {
                rulesUpdated = true;
            }
        }

        if (request.getName() != null) {
            entity.setName(request.getName());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getStatus() != null) {
            entity.setStatus(request.getStatus());
        }

        if (rulesUpdated) {
            int newVersion = entity.getActiveVersion() + 1;
            entity.setActiveVersion(newVersion);
            entity.setRulesConfig(newRulesJson);

            ReferralResumeCompletenessPolicyVersionEntity version = ReferralResumeCompletenessPolicyVersionEntity.builder()
                    .policyId(entity.getId())
                    .versionNumber(newVersion)
                    .rulesConfig(newRulesJson)
                    .changeSummary(request.getChangeSummary() != null ? request.getChangeSummary() : "Updated rules to version " + newVersion)
                    .createdByUserId(principal != null ? principal.getId() : null)
                    .effectiveFrom(LocalDateTime.now())
                    .build();
            versionRepository.save(version);
            log.info("Bumped referral completeness policy {} to version {}", entity.getPolicyCode(), newVersion);
        }

        ReferralResumeCompletenessPolicyEntity saved = policyRepository.save(entity);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CompletenessPolicyDto getPolicyById(Long policyId, UserPrincipal principal) {
        ReferralResumeCompletenessPolicyEntity entity = policyRepository.findById(policyId)
                .orElseThrow(() -> new ReferralNotFoundException("Completeness policy not found with id: " + policyId));
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public CompletenessPolicyDto getPolicyByCode(String policyCode, UserPrincipal principal) {
        ReferralResumeCompletenessPolicyEntity entity = policyRepository.findByPolicyCode(policyCode)
                .orElseThrow(() -> new ReferralNotFoundException("Completeness policy not found with code: " + policyCode));
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompletenessPolicyDto> getPoliciesForCompany(Long companyId, UserPrincipal principal) {
        List<ReferralResumeCompletenessPolicyEntity> policies = policyRepository.findByCompanyId(companyId);
        return policies.stream().map(this::mapToDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompletenessPolicyVersionDto> getPolicyVersions(Long policyId, UserPrincipal principal) {
        ReferralResumeCompletenessPolicyEntity entity = policyRepository.findById(policyId)
                .orElseThrow(() -> new ReferralNotFoundException("Completeness policy not found with id: " + policyId));

        List<ReferralResumeCompletenessPolicyVersionEntity> versions = versionRepository.findByPolicyIdOrderByVersionNumberDesc(policyId);
        return versions.stream().map(this::mapVersionToDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CompletenessPolicyDto resolveEffectivePolicy(Long companyId, Long jobId, Long campaignId) {
        // Precedence: JOB > CAMPAIGN > COMPANY > PLATFORM_DEFAULT
        if (jobId != null) {
            Optional<ReferralResumeCompletenessPolicyEntity> jobPolicy = policyRepository.findFirstByJobIdAndStatus(jobId, CompletenessPolicyStatus.ACTIVE);
            if (jobPolicy.isPresent()) {
                log.debug("Resolved JOB scope policy: {}", jobPolicy.get().getPolicyCode());
                return mapToDto(jobPolicy.get());
            }
        }

        if (campaignId != null) {
            Optional<ReferralResumeCompletenessPolicyEntity> campPolicy = policyRepository.findFirstByCampaignIdAndStatus(campaignId, CompletenessPolicyStatus.ACTIVE);
            if (campPolicy.isPresent()) {
                log.debug("Resolved CAMPAIGN scope policy: {}", campPolicy.get().getPolicyCode());
                return mapToDto(campPolicy.get());
            }
        }

        if (companyId != null) {
            Optional<ReferralResumeCompletenessPolicyEntity> companyPolicy = policyRepository.findFirstByCompanyIdAndScopeAndStatus(companyId, CompletenessPolicyScope.COMPANY, CompletenessPolicyStatus.ACTIVE);
            if (companyPolicy.isPresent()) {
                log.debug("Resolved COMPANY scope policy: {}", companyPolicy.get().getPolicyCode());
                return mapToDto(companyPolicy.get());
            }
        }

        // Platform default fallback
        Optional<ReferralResumeCompletenessPolicyEntity> defaultPolicy = policyRepository.findFirstByScopeAndStatus(CompletenessPolicyScope.PLATFORM_DEFAULT, CompletenessPolicyStatus.ACTIVE);
        if (defaultPolicy.isPresent()) {
            return mapToDto(defaultPolicy.get());
        }

        return policyRepository.findByPolicyCode("POLICY_PLATFORM_DEFAULT")
                .map(this::mapToDto)
                .orElseGet(this::createFallbackDefaultPolicy);
    }

    private CompletenessPolicyDto createFallbackDefaultPolicy() {
        return CompletenessPolicyDto.builder()
                .id(0L)
                .policyCode("POLICY_PLATFORM_DEFAULT")
                .name("Platform Default Fallback Policy")
                .scope(CompletenessPolicyScope.PLATFORM_DEFAULT)
                .activeVersion(1)
                .status(CompletenessPolicyStatus.ACTIVE)
                .rules(Collections.emptyList())
                .build();
    }

    private String serializeRules(List<CompletenessRuleConfigDto> rules) {
        if (rules == null || rules.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(rules);
        } catch (Exception e) {
            log.error("Failed to serialize completeness rules", e);
            return "[]";
        }
    }

    public List<CompletenessRuleConfigDto> deserializeRules(String json) {
        if (json == null || json.trim().isEmpty() || json.equals("[]")) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<CompletenessRuleConfigDto>>() {});
        } catch (Exception e) {
            log.error("Failed to deserialize completeness rules: {}", json, e);
            return new ArrayList<>();
        }
    }

    private CompletenessPolicyDto mapToDto(ReferralResumeCompletenessPolicyEntity entity) {
        return CompletenessPolicyDto.builder()
                .id(entity.getId())
                .policyCode(entity.getPolicyCode())
                .name(entity.getName())
                .description(entity.getDescription())
                .scope(entity.getScope())
                .companyId(entity.getCompanyId())
                .jobId(entity.getJobId())
                .campaignId(entity.getCampaignId())
                .activeVersion(entity.getActiveVersion())
                .status(entity.getStatus())
                .rules(deserializeRules(entity.getRulesConfig()))
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private CompletenessPolicyVersionDto mapVersionToDto(ReferralResumeCompletenessPolicyVersionEntity version) {
        return CompletenessPolicyVersionDto.builder()
                .id(version.getId())
                .policyId(version.getPolicyId())
                .versionNumber(version.getVersionNumber())
                .rules(deserializeRules(version.getRulesConfig()))
                .changeSummary(version.getChangeSummary())
                .createdByUserId(version.getCreatedByUserId())
                .effectiveFrom(version.getEffectiveFrom())
                .build();
    }

    private void verifyAdminOrCompanyAdmin(UserPrincipal principal, Long companyId) {
        if (principal == null) return;
        boolean isAdmin = principal.getAuthorities() != null && principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));
        if (isAdmin) return;

        boolean isCompanyAdmin = principal.getAuthorities() != null && principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_COMPANY_ADMIN"));

        if (!isCompanyAdmin) {
            throw new ReferralAccessDeniedException("User is not authorized to configure referral resume completeness policies");
        }
    }
}


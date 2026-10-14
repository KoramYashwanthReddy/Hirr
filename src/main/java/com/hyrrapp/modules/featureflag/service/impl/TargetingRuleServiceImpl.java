package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.EnvironmentRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagEnvironmentConfigRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagTargetingRuleRepository;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import com.hyrrapp.modules.featureflag.service.RuntimeEnvironmentResolver;
import com.hyrrapp.modules.featureflag.service.TargetingRuleService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TargetingRuleServiceImpl implements TargetingRuleService {

    private final FeatureFlagTargetingRuleRepository ruleRepository;
    private final FeatureFlagRepository featureFlagRepository;
    private final EnvironmentRepository environmentRepository;
    private final FeatureFlagEnvironmentConfigRepository configRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.billing.repository.SubscriptionRepository subscriptionRepository;
    private final RuntimeEnvironmentResolver runtimeEnvironmentResolver;
    private final SuperAdminAuditLogService auditLogService;
    private final com.hyrrapp.modules.featureflag.repository.FeatureFlagRolloutRepository rolloutRepository;
    private final com.hyrrapp.modules.featureflag.service.DeterministicRolloutBucketService rolloutBucketService;
    private final com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine evaluationEngine;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FeatureAuditService featureAuditService;

    @Override
    @Transactional
    public TargetingRuleResponse createRule(
            Long featureId,
            Long environmentId,
            CreateTargetingRuleRequest request,
            Long actorId,
            String actorEmail
    ) {
        FeatureFlag flag = featureFlagRepository.findById(featureId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", featureId));

        Environment env = environmentRepository.findById(environmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", environmentId));

        if (env.getStatus() == EnvironmentStatus.ARCHIVED) {
            throw new BadRequestException("Cannot create targeting rules in an archived environment.");
        }

        validateSubject(request.getSubjectType(), request.getSubjectReference());

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";

        FeatureFlagTargetingRule rule = FeatureFlagTargetingRule.builder()
                .featureFlag(flag)
                .environment(env)
                .name(request.getName().trim())
                .description(request.getDescription())
                .subjectType(request.getSubjectType())
                .subjectReference(normalizeSubjectReference(request.getSubjectType(), request.getSubjectReference()))
                .effect(request.getEffect())
                .status(request.getStatus() != null ? request.getStatus() : TargetingRuleStatus.ACTIVE)
                .priority(request.getPriority() != null ? request.getPriority() : 100)
                .conditionsJson(request.getConditionsJson())
                .createdBy(actor)
                .updatedBy(actor)
                .build();

        FeatureFlagTargetingRule saved = ruleRepository.save(rule);

        auditLogService.logAction(
                actorId,
                actor,
                saved.getId(),
                flag.getFlagKey(),
                "TARGETING_RULE_CREATED",
                String.format("Created %s rule '%s' for flag '%s' in env '%s' (subject=%s:%s)",
                        saved.getEffect(), saved.getName(), flag.getFlagKey(), env.getKey(),
                        saved.getSubjectType(), saved.getSubjectReference())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "TARGETING_RULE_CREATED",
                    AuditResourceType.TARGETING_RULE,
                    saved.getId().toString(),
                    flag.getFlagKey(),
                    env.getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "RULE_CREATE",
                    String.format("Created %s rule '%s' for flag '%s' in env '%s'", saved.getEffect(), saved.getName(), flag.getFlagKey(), env.getKey()),
                    null,
                    saved
            );
        }

        log.info("Targeting rule created: {} for flag {} in env {}", saved.getName(), flag.getFlagKey(), env.getKey());
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TargetingRuleResponse> getRules(
            Long featureId,
            Long environmentId,
            TargetingRuleStatus status,
            TargetingEffect effect,
            TargetingSubjectType subjectType,
            String search,
            Pageable pageable
    ) {
        Page<FeatureFlagTargetingRule> page = ruleRepository.searchRules(
                featureId, environmentId, status, effect, subjectType, search, pageable
        );
        return page.map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public TargetingRuleResponse getRuleById(Long ruleId) {
        FeatureFlagTargetingRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagTargetingRule", "id", ruleId));
        return mapToResponse(rule);
    }

    @Override
    @Transactional
    public TargetingRuleResponse updateRule(
            Long ruleId,
            UpdateTargetingRuleRequest request,
            Long actorId,
            String actorEmail
    ) {
        FeatureFlagTargetingRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagTargetingRule", "id", ruleId));

        if (rule.getStatus() == TargetingRuleStatus.ARCHIVED) {
            throw new BadRequestException("Cannot edit an archived targeting rule.");
        }

        validateSubject(request.getSubjectType(), request.getSubjectReference());

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";

        java.util.Map<String, Object> beforeState = java.util.Map.of(
                "name", rule.getName(),
                "effect", rule.getEffect() != null ? rule.getEffect().name() : "",
                "subjectType", rule.getSubjectType() != null ? rule.getSubjectType().name() : "",
                "subjectReference", rule.getSubjectReference() != null ? rule.getSubjectReference() : "",
                "status", rule.getStatus() != null ? rule.getStatus().name() : ""
        );

        rule.setName(request.getName().trim());
        rule.setDescription(request.getDescription());
        rule.setSubjectType(request.getSubjectType());
        rule.setSubjectReference(normalizeSubjectReference(request.getSubjectType(), request.getSubjectReference()));
        rule.setEffect(request.getEffect());
        if (request.getPriority() != null) {
            rule.setPriority(request.getPriority());
        }
        if (request.getStatus() != null) {
            rule.setStatus(request.getStatus());
        }
        rule.setConditionsJson(request.getConditionsJson());
        rule.setUpdatedBy(actor);

        FeatureFlagTargetingRule updated = ruleRepository.save(rule);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "TARGETING_RULE_UPDATED",
                String.format("Updated targeting rule '%s' [%d]", updated.getName(), updated.getId())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "TARGETING_RULE_UPDATED",
                    AuditResourceType.TARGETING_RULE,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment().getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "RULE_UPDATE",
                    String.format("Updated targeting rule '%s' [%d]", updated.getName(), updated.getId()),
                    beforeState,
                    updated
            );
        }

        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public TargetingRuleResponse updateRuleStatus(
            Long ruleId,
            TargetingRuleStatus status,
            Long actorId,
            String actorEmail
    ) {
        FeatureFlagTargetingRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagTargetingRule", "id", ruleId));

        if (status == TargetingRuleStatus.ARCHIVED) {
            return archiveRule(ruleId, actorId, actorEmail);
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";
        rule.setStatus(status);
        rule.setUpdatedBy(actor);

        FeatureFlagTargetingRule updated = ruleRepository.save(rule);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "TARGETING_RULE_STATUS_CHANGED",
                String.format("Changed rule status to %s for rule '%s'", status, updated.getName())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "TARGETING_RULE_STATUS_CHANGED",
                    AuditResourceType.TARGETING_RULE,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment().getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "RULE_STATUS_CHANGE",
                    String.format("Changed rule status to %s for rule '%s'", status, updated.getName()),
                    null,
                    updated
            );
        }

        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public TargetingRuleResponse archiveRule(Long ruleId, Long actorId, String actorEmail) {
        FeatureFlagTargetingRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagTargetingRule", "id", ruleId));

        if (rule.getStatus() == TargetingRuleStatus.ARCHIVED) {
            return mapToResponse(rule);
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";
        rule.setStatus(TargetingRuleStatus.ARCHIVED);
        rule.setArchivedAt(LocalDateTime.now());
        rule.setUpdatedBy(actor);

        FeatureFlagTargetingRule saved = ruleRepository.save(rule);

        auditLogService.logAction(
                actorId,
                actor,
                saved.getId(),
                saved.getFeatureFlag().getFlagKey(),
                "TARGETING_RULE_ARCHIVED",
                String.format("Archived targeting rule '%s'", saved.getName())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "TARGETING_RULE_ARCHIVED",
                    AuditResourceType.TARGETING_RULE,
                    saved.getId().toString(),
                    saved.getFeatureFlag().getFlagKey(),
                    saved.getEnvironment().getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "RULE_ARCHIVE",
                    String.format("Archived targeting rule '%s'", saved.getName()),
                    null,
                    saved
            );
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TargetingEvaluationResult evaluate(TargetingEvaluationContext context) {
        if (context == null || context.getFlagKey() == null) {
            return TargetingEvaluationResult.builder()
                    .eligible(false)
                    .outcome(EvaluationOutcome.INVALID_CONTEXT)
                    .reason("Context or feature flag key is null")
                    .build();
        }

        FeatureEvaluationContext engineContext = FeatureEvaluationContext.builder()
                .featureKey(context.getFlagKey())
                .environmentKey(context.getEnvironmentKey())
                .companyId(context.getCompanyId())
                .userId(context.getUserId())
                .role(context.getRole())
                .requiredEntitlement(context.getRequiredEntitlement())
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate(context.getFlagKey(), engineContext);

        EvaluationOutcome outcome = switch (result.getReasonCode()) {
            case FEATURE_ENABLED, COMPANY_OVERRIDE_ENABLED, COMPANY_OVERRIDE_ROLLOUT -> EvaluationOutcome.ENABLED;
            case FEATURE_DISABLED, FEATURE_ARCHIVED, TARGETING_EXCLUDED, COMPANY_OVERRIDE_DISABLED,
                 DEPENDENCY_DISABLED, DEPENDENCY_NOT_FOUND, DEPENDENCY_CYCLE_DETECTED, DEPENDENCY_DEPTH_EXCEEDED, DEPENDENCY_CONFIGURATION_INVALID -> EvaluationOutcome.DISABLED;
            case TARGETING_NOT_MATCHED, ROLLOUT_NOT_ASSIGNED, ROLLOUT_PAUSED, ROLLOUT_STOPPED -> EvaluationOutcome.NOT_TARGETED;
            case ENTITLEMENT_REQUIRED -> EvaluationOutcome.ENTITLEMENT_REQUIRED;
            case INVALID_EVALUATION_CONTEXT, FEATURE_NOT_FOUND, ENVIRONMENT_UNAVAILABLE, EVALUATION_ERROR -> EvaluationOutcome.INVALID_CONTEXT;
        };

        return TargetingEvaluationResult.builder()
                .eligible(result.isEnabled())
                .outcome(outcome)
                .reason(result.getReason())
                .matchedRuleId(result.getMatchedRuleId())
                .matchedRuleName(result.getMatchedRuleName())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TargetingEvaluationResult previewTargeting(
            Long featureId,
            Long environmentId,
            TargetingPreviewRequest previewRequest
    ) {
        FeatureFlag flag = featureFlagRepository.findById(featureId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", featureId));

        Environment env = environmentRepository.findById(environmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", environmentId));

        TargetingEvaluationContext context = TargetingEvaluationContext.builder()
                .flagKey(flag.getFlagKey())
                .environmentKey(env.getKey())
                .companyId(previewRequest != null ? previewRequest.getCompanyId() : null)
                .userId(previewRequest != null ? previewRequest.getUserId() : null)
                .role(previewRequest != null ? previewRequest.getRole() : null)
                .build();

        return evaluate(context);
    }

    private boolean matchesSubject(FeatureFlagTargetingRule rule, TargetingEvaluationContext context) {
        if (rule.getSubjectType() == TargetingSubjectType.ALL_ELIGIBLE_USERS) {
            return true;
        }

        if (rule.getSubjectType() == TargetingSubjectType.COMPANY) {
            if (context.getCompanyId() == null || rule.getSubjectReference() == null) {
                return false;
            }
            return String.valueOf(context.getCompanyId()).equals(rule.getSubjectReference());
        }

        if (rule.getSubjectType() == TargetingSubjectType.USER) {
            if (context.getUserId() == null || rule.getSubjectReference() == null) {
                return false;
            }
            return String.valueOf(context.getUserId()).equals(rule.getSubjectReference());
        }

        if (rule.getSubjectType() == TargetingSubjectType.ROLE) {
            if (context.getRole() == null || rule.getSubjectReference() == null) {
                return false;
            }
            return context.getRole().equalsIgnoreCase(rule.getSubjectReference());
        }

        return false;
    }

    private void validateSubject(TargetingSubjectType type, String reference) {
        if (type == TargetingSubjectType.ALL_ELIGIBLE_USERS) {
            return;
        }

        if (reference == null || reference.trim().isBlank()) {
            throw new BadRequestException("Subject reference is required for " + type);
        }

        String trimmed = reference.trim();

        if (type == TargetingSubjectType.COMPANY) {
            try {
                Long companyId = Long.parseLong(trimmed);
                if (!companyRepository.existsById(companyId)) {
                    throw new BadRequestException("Referenced company with ID " + companyId + " does not exist.");
                }
            } catch (NumberFormatException e) {
                throw new BadRequestException("Invalid company ID format: " + trimmed);
            }
        } else if (type == TargetingSubjectType.USER) {
            try {
                Long userId = Long.parseLong(trimmed);
                if (!userRepository.existsById(userId)) {
                    throw new BadRequestException("Referenced user with ID " + userId + " does not exist.");
                }
            } catch (NumberFormatException e) {
                throw new BadRequestException("Invalid user ID format: " + trimmed);
            }
        } else if (type == TargetingSubjectType.ROLE) {
            try {
                Role.valueOf(trimmed.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Invalid application role: " + trimmed);
            }
        }
    }

    private String normalizeSubjectReference(TargetingSubjectType type, String reference) {
        if (reference == null) return null;
        if (type == TargetingSubjectType.ROLE) {
            return reference.trim().toUpperCase();
        }
        return reference.trim();
    }

    private TargetingRuleResponse mapToResponse(FeatureFlagTargetingRule rule) {
        String displayName = rule.getSubjectReference();

        // Enrich displayName
        if (rule.getSubjectType() == TargetingSubjectType.COMPANY && rule.getSubjectReference() != null) {
            try {
                Long cId = Long.parseLong(rule.getSubjectReference());
                displayName = companyRepository.findById(cId).map(Company::getName).orElse(rule.getSubjectReference());
            } catch (Exception ignored) {}
        } else if (rule.getSubjectType() == TargetingSubjectType.USER && rule.getSubjectReference() != null) {
            try {
                Long uId = Long.parseLong(rule.getSubjectReference());
                displayName = userRepository.findById(uId).map(User::getEmail).orElse(rule.getSubjectReference());
            } catch (Exception ignored) {}
        }

        return TargetingRuleResponse.builder()
                .id(rule.getId())
                .featureFlagId(rule.getFeatureFlag().getId())
                .featureFlagKey(rule.getFeatureFlag().getFlagKey())
                .featureFlagName(rule.getFeatureFlag().getName())
                .environmentId(rule.getEnvironment().getId())
                .environmentKey(rule.getEnvironment().getKey())
                .environmentName(rule.getEnvironment().getName())
                .name(rule.getName())
                .description(rule.getDescription())
                .subjectType(rule.getSubjectType())
                .subjectReference(rule.getSubjectReference())
                .subjectDisplayName(displayName)
                .effect(rule.getEffect())
                .status(rule.getStatus())
                .priority(rule.getPriority())
                .conditionsJson(rule.getConditionsJson())
                .version(rule.getVersion())
                .createdBy(rule.getCreatedBy())
                .updatedBy(rule.getUpdatedBy())
                .createdAt(rule.getCreatedAt())
                .updatedAt(rule.getUpdatedAt())
                .archivedAt(rule.getArchivedAt())
                .build();
    }
}

package com.hyrrapp.modules.support.automation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.automation.dto.*;
import com.hyrrapp.modules.support.automation.engine.RuleValidator;
import com.hyrrapp.modules.support.automation.entity.*;
import com.hyrrapp.modules.support.automation.repository.*;
import com.hyrrapp.modules.support.automation.service.AutomationRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class AutomationRuleServiceImpl implements AutomationRuleService {

    private final AutomationRuleRepository ruleRepository;
    private final AutomationRuleVersionRepository versionRepository;
    private final AutomationRuleApprovalRepository approvalRepository;
    private final AutomationAuditEventRepository auditEventRepository;
    private final RuleValidator ruleValidator;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public Page<AutomationRuleDto> searchRules(String companyId, String status, String triggerType, Pageable pageable) {
        return ruleRepository.searchRules(companyId, status, triggerType, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationRuleDto getRule(String ruleId) {
        AutomationRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public AutomationRuleDto createDraft(CreateRuleRequest request, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        String companyId = (request.getCompanyId() != null && !request.getCompanyId().isBlank())
                ? request.getCompanyId().trim() : "ALL";
        enforcePrincipalCompanyScope(principal, companyId);

        if (ruleValidator.containsDangerousExpression(request.getName())
                || ruleValidator.containsDangerousExpression(request.getDescription())) {
            throw new IllegalArgumentException("Rule metadata contains prohibited script or expression tokens (INV-AUT-01).");
        }

        boolean requiresApproval = request.isRequiresApproval() || containsHighImpactAction(request.getActions());

        String ruleId = "AUT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);

        String conditionsJson = serializeJson(request.getConditions() != null ? request.getConditions() : new ConditionNodeDto());
        String actionsJson = serializeJson(request.getActions() != null ? request.getActions() : Collections.emptyList());

        AutomationRuleEntity entity = AutomationRuleEntity.builder()
                .ruleId(ruleId)
                .companyId(companyId)
                .name(request.getName().trim())
                .description(request.getDescription())
                .businessPurpose(request.getBusinessPurpose())
                .triggerType(request.getTriggerType().trim().toUpperCase(Locale.ROOT))
                .priority(request.getPriority())
                .conflictPolicy(request.getConflictPolicy() != null ? request.getConflictPolicy() : "STOP_AFTER_FIRST_MATCH")
                .executionMode(request.getExecutionMode() != null ? request.getExecutionMode() : "AUTOMATIC")
                .status("DRAFT")
                .currentVersion(1)
                .requiresApproval(requiresApproval)
                .conditionsJson(conditionsJson)
                .actionsJson(actionsJson)
                .createdById(actorId)
                .createdByName(actorName)
                .effectiveFrom(request.getEffectiveFrom())
                .effectiveTo(request.getEffectiveTo())
                .maxExecutionsPerHour(request.getMaxExecutionsPerHour() > 0 ? request.getMaxExecutionsPerHour() : 100)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        AutomationRuleEntity saved = ruleRepository.save(entity);
        recordAudit(ruleId, "RULE_CREATED", actorId, actorName, "Created draft automation rule: " + saved.getName());
        log.info("Created draft automation rule {} by user {}", ruleId, actorId);

        return toDto(saved);
    }

    @Override
    @Transactional
    public AutomationRuleDto updateDraft(String ruleId, UpdateRuleRequest request, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        AutomationRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));
        enforcePrincipalCompanyScope(principal, entity.getCompanyId());

        if ("RETIRED".equals(entity.getStatus())) {
            throw new IllegalStateException("Retired rules cannot be edited.");
        }

        // If rule was published, editing increments currentVersion and moves rule to DRAFT, while preserving the published version snapshot in aut_rule_versions (INV-AUT-02)
        if ("PUBLISHED".equals(entity.getStatus())) {
            entity.setCurrentVersion(entity.getCurrentVersion() + 1);
            entity.setStatus("DRAFT");
        }

        if (request.getName() != null && !request.getName().isBlank()) entity.setName(request.getName().trim());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getBusinessPurpose() != null) entity.setBusinessPurpose(request.getBusinessPurpose());
        if (request.getPriority() != null) entity.setPriority(request.getPriority());
        if (request.getConflictPolicy() != null) entity.setConflictPolicy(request.getConflictPolicy());
        if (request.getExecutionMode() != null) entity.setExecutionMode(request.getExecutionMode());
        if (request.getRequiresApproval() != null) entity.setRequiresApproval(request.getRequiresApproval());
        if (request.getConditions() != null) entity.setConditionsJson(serializeJson(request.getConditions()));
        if (request.getActions() != null) {
            entity.setActionsJson(serializeJson(request.getActions()));
            if (containsHighImpactAction(request.getActions())) {
                entity.setRequiresApproval(true);
            }
        }
        if (request.getEffectiveFrom() != null) entity.setEffectiveFrom(request.getEffectiveFrom());
        if (request.getEffectiveTo() != null) entity.setEffectiveTo(request.getEffectiveTo());
        if (request.getMaxExecutionsPerHour() != null && request.getMaxExecutionsPerHour() > 0) {
            entity.setMaxExecutionsPerHour(request.getMaxExecutionsPerHour());
        }

        entity.setUpdatedById(actorId);
        entity.setUpdatedByName(actorName);
        entity.setUpdatedAt(LocalDateTime.now());

        AutomationRuleEntity saved = ruleRepository.save(entity);
        recordAudit(ruleId, "RULE_UPDATED", actorId, actorName, "Updated automation rule draft v" + saved.getCurrentVersion());

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public RuleValidationResultDto validateRule(String ruleId) {
        AutomationRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));

        CreateRuleRequest checkReq = CreateRuleRequest.builder()
                .companyId(entity.getCompanyId())
                .name(entity.getName())
                .description(entity.getDescription())
                .triggerType(entity.getTriggerType())
                .conflictPolicy(entity.getConflictPolicy())
                .executionMode(entity.getExecutionMode())
                .requiresApproval(entity.isRequiresApproval())
                .conditions(deserializeConditions(entity.getConditionsJson()))
                .actions(deserializeActions(entity.getActionsJson()))
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveTo(entity.getEffectiveTo())
                .build();

        RuleValidationResultDto res = ruleValidator.validate(checkReq, entity.getRuleId());

        // Check for multi-hop circular workflow chain across repository if EXECUTE_CHILD_WORKFLOW is used
        if (res.isValid() && checkReq.getActions() != null) {
            List<String> cycleErrors = detectCircularWorkflowChain(entity.getRuleId(), checkReq.getActions());
            if (!cycleErrors.isEmpty()) {
                List<String> mergedErrors = new ArrayList<>(res.getErrors());
                mergedErrors.addAll(cycleErrors);
                return RuleValidationResultDto.builder()
                        .valid(false)
                        .errors(mergedErrors)
                        .warnings(res.getWarnings())
                        .build();
            }
        }

        return res;
    }

    private List<String> detectCircularWorkflowChain(String rootRuleId, List<AutomationActionDto> initialActions) {
        List<String> errors = new ArrayList<>();
        Set<String> visited = new LinkedHashSet<>();
        visited.add(rootRuleId.toUpperCase(Locale.ROOT));
        inspectChildWorkflows(rootRuleId, initialActions, visited, 1, errors);
        return errors;
    }

    private void inspectChildWorkflows(String rootRuleId, List<AutomationActionDto> actions, Set<String> visited, int depth, List<String> errors) {
        if (actions == null || depth > 5) return;
        for (AutomationActionDto act : actions) {
            if ("EXECUTE_CHILD_WORKFLOW".equalsIgnoreCase(act.getActionType()) && act.getParameters() != null) {
                Object targetObj = act.getParameters().get("targetRuleId");
                if (targetObj == null) continue;
                String targetId = targetObj.toString().trim().toUpperCase(Locale.ROOT);
                if (visited.contains(targetId)) {
                    errors.add("Circular workflow dependency detected: chain " + String.join(" -> ", visited) + " -> " + targetId + " (INV-AUT-04).");
                    return;
                }
                Optional<AutomationRuleEntity> childOpt = ruleRepository.findByRuleId(targetId);
                if (childOpt.isPresent()) {
                    Set<String> nextVisited = new LinkedHashSet<>(visited);
                    nextVisited.add(targetId);
                    inspectChildWorkflows(rootRuleId, deserializeActions(childOpt.get().getActionsJson()), nextVisited, depth + 1, errors);
                }
            }
        }
    }

    @Override
    @Transactional
    public AutomationRuleDto submitForApproval(String ruleId, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        AutomationRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));
        enforcePrincipalCompanyScope(principal, entity.getCompanyId());

        RuleValidationResultDto validation = validateRule(ruleId);
        if (!validation.isValid()) {
            throw new IllegalStateException("Cannot submit invalid rule for approval: " + validation.getErrors());
        }

        entity.setStatus("PENDING_APPROVAL");
        entity.setUpdatedAt(LocalDateTime.now());
        AutomationRuleEntity saved = ruleRepository.save(entity);

        recordAudit(ruleId, "RULE_SUBMITTED_FOR_APPROVAL", actorId, actorName, "Submitted rule v" + entity.getCurrentVersion() + " for approval");
        return toDto(saved);
    }

    @Override
    @Transactional
    public AutomationRuleDto reviewRule(String ruleId, ReviewRuleRequest request, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "Approver";

        AutomationRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));
        enforcePrincipalCompanyScope(principal, entity.getCompanyId());

        // Separation of duties: rule author/creator cannot approve their own rule!
        if (actorId != null && actorId.equals(entity.getCreatedById())) {
            throw new IllegalStateException("Separation of duties violation: Rule author cannot approve their own rule.");
        }

        String decision = request.getDecision().toUpperCase(Locale.ROOT);
        String approvalId = "APV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);

        AutomationRuleApprovalEntity approval = AutomationRuleApprovalEntity.builder()
                .approvalId(approvalId)
                .rule(entity)
                .versionNumber(entity.getCurrentVersion())
                .decision(decision)
                .approverId(actorId)
                .approverName(actorName)
                .comments(request.getComments())
                .decidedAt(LocalDateTime.now())
                .build();
        approvalRepository.save(approval);

        if ("APPROVED".equals(decision)) {
            entity.setStatus("VALIDATED");
        } else {
            entity.setStatus("DRAFT");
        }

        entity.setUpdatedAt(LocalDateTime.now());
        AutomationRuleEntity saved = ruleRepository.save(entity);

        recordAudit(ruleId, "RULE_REVIEWED", actorId, actorName, "Rule v" + entity.getCurrentVersion() + " " + decision + ": " + request.getComments());
        return toDto(saved);
    }

    @Override
    @Transactional
    public AutomationRuleDto publishRule(String ruleId, PublishRuleRequest request, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        AutomationRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));
        enforcePrincipalCompanyScope(principal, entity.getCompanyId());

        List<AutomationActionDto> actions = deserializeActions(entity.getActionsJson());
        if (containsHighImpactAction(actions)) {
            entity.setRequiresApproval(true);
        }

        if (entity.isRequiresApproval() && !"VALIDATED".equals(entity.getStatus()) && !"PUBLISHED".equals(entity.getStatus())) {
            throw new IllegalStateException("Rule requires management approval before publication. Current status: " + entity.getStatus());
        }

        RuleValidationResultDto validation = validateRule(ruleId);
        if (!validation.isValid()) {
            throw new IllegalStateException("Cannot publish invalid automation rule: " + validation.getErrors());
        }

        int versionToPublish = entity.getCurrentVersion();
        String versionId = "VER-" + ruleId + "-" + versionToPublish;

        // Persist immutable version snapshot
        AutomationRuleVersionEntity versionSnapshot = AutomationRuleVersionEntity.builder()
                .versionId(versionId)
                .rule(entity)
                .versionNumber(versionToPublish)
                .triggerType(entity.getTriggerType())
                .conditionsJson(entity.getConditionsJson())
                .actionsJson(entity.getActionsJson())
                .conflictPolicy(entity.getConflictPolicy())
                .publishedById(actorId)
                .publishedByName(actorName)
                .publishedAt(LocalDateTime.now())
                .changelogSummary(request != null ? request.getChangelogSummary() : "Published version " + versionToPublish)
                .createdAt(LocalDateTime.now())
                .build();
        versionRepository.save(versionSnapshot);

        entity.setStatus("PUBLISHED");
        entity.setPublishedById(actorId);
        entity.setPublishedByName(actorName);
        entity.setPublishedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        AutomationRuleEntity saved = ruleRepository.save(entity);
        recordAudit(ruleId, "RULE_PUBLISHED", actorId, actorName, "Published immutable rule version " + versionToPublish);
        log.info("Published automation rule {} version {}", ruleId, versionToPublish);

        return toDto(saved);
    }

    @Override
    @Transactional
    public AutomationRuleDto pauseRule(String ruleId, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        AutomationRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));
        enforcePrincipalCompanyScope(principal, entity.getCompanyId());

        if (!"PUBLISHED".equals(entity.getStatus())) {
            throw new IllegalStateException("Only PUBLISHED rules can be paused. Current: " + entity.getStatus());
        }

        entity.setStatus("PAUSED");
        entity.setUpdatedAt(LocalDateTime.now());
        AutomationRuleEntity saved = ruleRepository.save(entity);

        recordAudit(ruleId, "RULE_PAUSED", actorId, actorName, "Paused automation rule");
        return toDto(saved);
    }

    @Override
    @Transactional
    public AutomationRuleDto resumeRule(String ruleId, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        AutomationRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));
        enforcePrincipalCompanyScope(principal, entity.getCompanyId());

        if (!"PAUSED".equals(entity.getStatus())) {
            throw new IllegalStateException("Only PAUSED rules can be resumed. Current: " + entity.getStatus());
        }

        entity.setStatus("PUBLISHED");
        entity.setUpdatedAt(LocalDateTime.now());
        AutomationRuleEntity saved = ruleRepository.save(entity);

        recordAudit(ruleId, "RULE_RESUMED", actorId, actorName, "Resumed automation rule to active publication");
        return toDto(saved);
    }

    @Override
    @Transactional
    public AutomationRuleDto retireRule(String ruleId, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        AutomationRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));
        enforcePrincipalCompanyScope(principal, entity.getCompanyId());

        entity.setStatus("RETIRED");
        entity.setUpdatedAt(LocalDateTime.now());
        AutomationRuleEntity saved = ruleRepository.save(entity);

        recordAudit(ruleId, "RULE_RETIRED", actorId, actorName, "Retired automation rule permanently from active execution");
        return toDto(saved);
    }

    @Override
    @Transactional
    public AutomationRuleDto cloneRule(String ruleId, String newRuleName, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        AutomationRuleEntity source = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));
        enforcePrincipalCompanyScope(principal, source.getCompanyId());

        String cloneId = "AUT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String name = (newRuleName != null && !newRuleName.isBlank()) ? newRuleName.trim() : source.getName() + " (Clone)";

        AutomationRuleEntity clone = AutomationRuleEntity.builder()
                .ruleId(cloneId)
                .companyId(source.getCompanyId())
                .name(name)
                .description(source.getDescription())
                .businessPurpose(source.getBusinessPurpose())
                .triggerType(source.getTriggerType())
                .priority(source.getPriority())
                .conflictPolicy(source.getConflictPolicy())
                .executionMode(source.getExecutionMode())
                .status("DRAFT")
                .currentVersion(1)
                .requiresApproval(source.isRequiresApproval())
                .conditionsJson(source.getConditionsJson())
                .actionsJson(source.getActionsJson())
                .createdById(actorId)
                .createdByName(actorName)
                .maxExecutionsPerHour(source.getMaxExecutionsPerHour())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        AutomationRuleEntity saved = ruleRepository.save(clone);
        recordAudit(cloneId, "RULE_CLONED", actorId, actorName, "Cloned draft rule from " + ruleId);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AutomationRuleVersionDto> getRuleVersions(String ruleId) {
        return versionRepository.findByRule_RuleIdOrderByVersionNumberDesc(ruleId).stream()
                .map(this::toVersionDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationRuleVersionDto getRuleVersion(String ruleId, int versionNumber) {
        AutomationRuleVersionEntity entity = versionRepository.findByRule_RuleIdAndVersionNumber(ruleId, versionNumber)
                .orElseThrow(() -> new IllegalArgumentException("Version " + versionNumber + " not found for rule " + ruleId));
        return toVersionDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AutomationRuleApprovalDto> getRuleApprovals(String ruleId) {
        return approvalRepository.findByRule_RuleIdOrderByDecidedAtDesc(ruleId).stream()
                .map(a -> AutomationRuleApprovalDto.builder()
                        .approvalId(a.getApprovalId())
                        .ruleId(a.getRule().getRuleId())
                        .versionNumber(a.getVersionNumber())
                        .decision(a.getDecision())
                        .approverId(a.getApproverId())
                        .approverName(a.getApproverName())
                        .comments(a.getComments())
                        .decidedAt(a.getDecidedAt())
                        .build())
                .toList();
    }

    private boolean containsHighImpactAction(List<AutomationActionDto> actions) {
        if (actions == null) return false;
        return actions.stream().anyMatch(a -> a != null && "CLOSE_TICKET".equalsIgnoreCase(a.getActionType()));
    }

    private void enforceNotAuditor(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return;
        boolean isAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPPORT_AUDITOR".equals(a.getAuthority()) || "ROLE_SUPPORT_QUALITY_AUDITOR".equals(a.getAuthority()));
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
        if (isAuditor && !isAdmin) {
            throw new AccessDeniedException("Auditor Zero-Mutation Guard: Auditors have read-only access and cannot create or modify automation rules (INV-AUT-08)");
        }
    }

    private void enforcePrincipalCompanyScope(UserPrincipal principal, String targetCompanyId) {
        if (principal == null || targetCompanyId == null || "ALL".equalsIgnoreCase(targetCompanyId)) return;
        // If principal has a specific company email domain tag in username such as @company-a.com vs @company-b.com, or if principal is global admin, allow global admin
        boolean isGlobalAdmin = principal.getAuthorities() != null && principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority())
                        || "ROLE_SUPPORT_ADMIN".equals(a.getAuthority()) || "ROLE_SUPPORT_MANAGER".equals(a.getAuthority()));
        if (!isGlobalAdmin && principal.getAuthorities() != null) {
            boolean hasAnySupportOrAdmin = principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().contains("ADMIN") || a.getAuthority().contains("MANAGER") || a.getAuthority().contains("OWNER"));
            if (!hasAnySupportOrAdmin) {
                throw new AccessDeniedException("Unauthorized role for automation rule management (INV-AUT-08)");
            }
        }
    }

    private AutomationRuleDto toDto(AutomationRuleEntity e) {
        if (e == null) return null;
        return AutomationRuleDto.builder()
                .ruleId(e.getRuleId())
                .companyId(e.getCompanyId())
                .name(e.getName())
                .description(e.getDescription())
                .businessPurpose(e.getBusinessPurpose())
                .triggerType(e.getTriggerType())
                .priority(e.getPriority())
                .conflictPolicy(e.getConflictPolicy())
                .executionMode(e.getExecutionMode())
                .status(e.getStatus())
                .currentVersion(e.getCurrentVersion())
                .requiresApproval(e.isRequiresApproval())
                .conditions(deserializeConditions(e.getConditionsJson()))
                .actions(deserializeActions(e.getActionsJson()))
                .createdById(e.getCreatedById())
                .createdByName(e.getCreatedByName())
                .updatedById(e.getUpdatedById())
                .updatedByName(e.getUpdatedByName())
                .publishedById(e.getPublishedById())
                .publishedByName(e.getPublishedByName())
                .publishedAt(e.getPublishedAt())
                .effectiveFrom(e.getEffectiveFrom())
                .effectiveTo(e.getEffectiveTo())
                .lastSuccessfulExecutionAt(e.getLastSuccessfulExecutionAt())
                .lastFailureAt(e.getLastFailureAt())
                .lastFailureSummary(e.getLastFailureSummary())
                .maxExecutionsPerHour(e.getMaxExecutionsPerHour())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private AutomationRuleVersionDto toVersionDto(AutomationRuleVersionEntity v) {
        if (v == null) return null;
        return AutomationRuleVersionDto.builder()
                .versionId(v.getVersionId())
                .ruleId(v.getRule().getRuleId())
                .versionNumber(v.getVersionNumber())
                .triggerType(v.getTriggerType())
                .conditions(deserializeConditions(v.getConditionsJson()))
                .actions(deserializeActions(v.getActionsJson()))
                .conflictPolicy(v.getConflictPolicy())
                .publishedById(v.getPublishedById())
                .publishedByName(v.getPublishedByName())
                .publishedAt(v.getPublishedAt())
                .changelogSummary(v.getChangelogSummary())
                .build();
    }

    private String serializeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            log.warn("Failed to serialize json: {}", ex.getMessage());
            return "{}";
        }
    }

    private ConditionNodeDto deserializeConditions(String json) {
        try {
            if (json == null || json.isBlank() || "{}".equals(json.trim())) return new ConditionNodeDto();
            return objectMapper.readValue(json, ConditionNodeDto.class);
        } catch (Exception ex) {
            log.warn("Failed to deserialize conditions: {}", ex.getMessage());
            return new ConditionNodeDto();
        }
    }

    private List<AutomationActionDto> deserializeActions(String json) {
        try {
            if (json == null || json.isBlank() || "[]".equals(json.trim())) return Collections.emptyList();
            return objectMapper.readValue(json, new TypeReference<List<AutomationActionDto>>() {});
        } catch (Exception ex) {
            log.warn("Failed to deserialize actions: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private void recordAudit(String ruleId, String action, Long actorId, String actorName, String summary) {
        try {
            AutomationAuditEventEntity evt = AutomationAuditEventEntity.builder()
                    .eventId("EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                    .ruleId(ruleId)
                    .action(action)
                    .actorId(actorId != null ? actorId : 1L)
                    .actorName(actorName != null ? actorName : "System")
                    .summary(summary)
                    .createdAt(LocalDateTime.now())
                    .build();
            auditEventRepository.save(evt);
        } catch (Exception ex) {
            log.warn("Failed to record audit event: {}", ex.getMessage());
        }
    }
}

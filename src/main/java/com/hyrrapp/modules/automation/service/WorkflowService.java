package com.hyrrapp.modules.automation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.WorkflowLifecycleTransitionRequest;
import com.hyrrapp.modules.automation.dto.WorkflowRequest;
import com.hyrrapp.modules.automation.dto.WorkflowResponse;
import com.hyrrapp.modules.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.WorkflowLifecycleStatus;
import com.hyrrapp.modules.automation.mapper.AutomationMapper;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class WorkflowService {

    private final AutomationRuleRepository ruleRepository;
    private final AutomationExecutionRepository executionRepository;
    private final WorkflowCatalog catalog;
    private final ConditionEvaluator conditionEvaluator;
    private final ObjectMapper objectMapper;
    private final Optional<CompanyMemberRepository> companyMemberRepository;

    @Autowired
    public WorkflowService(
            AutomationRuleRepository ruleRepository,
            AutomationExecutionRepository executionRepository,
            WorkflowCatalog catalog,
            ConditionEvaluator conditionEvaluator,
            ObjectMapper objectMapper,
            Optional<CompanyMemberRepository> companyMemberRepository
    ) {
        this.ruleRepository = ruleRepository;
        this.executionRepository = executionRepository;
        this.catalog = catalog;
        this.conditionEvaluator = conditionEvaluator;
        this.objectMapper = objectMapper;
        this.companyMemberRepository = companyMemberRepository != null ? companyMemberRepository : Optional.empty();
    }

    public WorkflowService(
            AutomationRuleRepository ruleRepository,
            AutomationExecutionRepository executionRepository,
            WorkflowCatalog catalog,
            ConditionEvaluator conditionEvaluator,
            ObjectMapper objectMapper
    ) {
        this(ruleRepository, executionRepository, catalog, conditionEvaluator, objectMapper, Optional.empty());
    }

    @Transactional(readOnly = true)
    public List<WorkflowResponse> list(UserPrincipal p) {
        Set<Long> userCompanyIds = resolveUserCompanyIds(p);
        List<AutomationRule> rules = ruleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(p.getId());
        Set<Long> ruleIds = rules.stream().map(AutomationRule::getId).collect(Collectors.toSet());

        if (!userCompanyIds.isEmpty()) {
            for (Long compId : userCompanyIds) {
                List<AutomationRule> compRules = ruleRepository.findByCompanyIdOrderByPriorityAscIdAsc(compId);
                for (AutomationRule cr : compRules) {
                    if (ruleIds.add(cr.getId())) {
                        rules.add(cr);
                    }
                }
            }
        }
        return rules.stream().map(WorkflowResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public WorkflowResponse get(UserPrincipal p, Long id) {
        return WorkflowResponse.from(findAuthorized(p, id));
    }

    @Transactional
    public WorkflowResponse create(UserPrincipal p, WorkflowRequest q) {
        validate(q);
        AutomationRule r = new AutomationRule();
        apply(r, q);
        r.setOwnerUserId(p.getId());
        r.setCreatedBy(p.getEmail());
        r.setStatus("DRAFT");
        r.setLifecycleStatus(WorkflowLifecycleStatus.DRAFT);
        r.setEnabled(false);
        r.setWorkflowVersion(1);

        if (q.getCompanyId() != null) {
            assertCompanyAccess(p, q.getCompanyId());
            r.setCompanyId(q.getCompanyId());
        }

        return WorkflowResponse.from(ruleRepository.save(r));
    }

    @Transactional
    public WorkflowResponse update(UserPrincipal p, Long id, WorkflowRequest q) {
        validate(q);
        AutomationRule r = findAuthorized(p, id);

        if ("ACTIVE".equalsIgnoreCase(r.getStatus()) || r.getLifecycleStatus() == WorkflowLifecycleStatus.PUBLISHED) {
            throw new BadRequestException("Active workflows are immutable; pause before editing");
        }
        if ("ARCHIVED".equalsIgnoreCase(r.getStatus()) || r.getLifecycleStatus() == WorkflowLifecycleStatus.RETIRED) {
            throw new BadRequestException("Archived workflows cannot be changed");
        }

        if (q.getCompanyId() != null && !Objects.equals(q.getCompanyId(), r.getCompanyId())) {
            assertCompanyAccess(p, q.getCompanyId());
            r.setCompanyId(q.getCompanyId());
        }

        apply(r, q);
        r.setWorkflowVersion((r.getWorkflowVersion() == null ? 1 : r.getWorkflowVersion()) + 1);
        r.setLifecycleStatus(WorkflowLifecycleStatus.DRAFT);
        r.setStatus("DRAFT");
        r.setEnabled(false);
        return WorkflowResponse.from(ruleRepository.save(r));
    }

    @Transactional
    public WorkflowResponse transition(UserPrincipal p, Long id, String target) {
        AutomationRule r = findAuthorized(p, id);
        String current = r.getStatus() == null ? "DRAFT" : r.getStatus().toUpperCase();

        if ("ARCHIVED".equals(current) || r.getLifecycleStatus() == WorkflowLifecycleStatus.RETIRED) {
            throw new BadRequestException("Archived workflows are terminal and cannot transition");
        }

        String normalizedTarget = target != null ? target.trim().toUpperCase() : "";
        if ("RESUME".equals(normalizedTarget)) {
            normalizedTarget = "ACTIVE";
        }

        if ("ACTIVE".equals(normalizedTarget)) {
            validate(r);
            if ("DISABLED".equals(current)) {
                throw new BadRequestException("Disabled workflows must be edited into a new draft before activation");
            }
            r.setEnabled(true);
            r.setStatus("ACTIVE");
            r.setLifecycleStatus(WorkflowLifecycleStatus.PUBLISHED);
            r.setPublishedAt(LocalDateTime.now());
        } else if ("PAUSED".equals(normalizedTarget)) {
            r.setEnabled(false);
            r.setStatus("PAUSED");
            r.setLifecycleStatus(WorkflowLifecycleStatus.PAUSED);
        } else if ("DISABLED".equals(normalizedTarget) || "ARCHIVED".equals(normalizedTarget)) {
            r.setEnabled(false);
            r.setStatus(normalizedTarget);
            r.setLifecycleStatus(WorkflowLifecycleStatus.RETIRED);
        } else {
            throw new BadRequestException("Unsupported workflow transition: " + target);
        }

        return WorkflowResponse.from(ruleRepository.save(r));
    }

    @Transactional
    public WorkflowResponse transitionLifecycle(UserPrincipal p, Long id, WorkflowLifecycleTransitionRequest req) {
        if (req == null || req.getTargetStatus() == null) {
            throw new BadRequestException("Target lifecycle status is required");
        }
        AutomationRule r = findAuthorized(p, id);
        WorkflowLifecycleStatus current = r.getLifecycleStatus() != null ? r.getLifecycleStatus() : WorkflowLifecycleStatus.DRAFT;
        WorkflowLifecycleStatus target = req.getTargetStatus();

        if (current == WorkflowLifecycleStatus.RETIRED) {
            throw new BadRequestException("Retired workflows cannot undergo lifecycle transitions");
        }

        switch (target) {
            case VALIDATING -> {
                validate(r);
                r.setLifecycleStatus(WorkflowLifecycleStatus.VALIDATING);
            }
            case READY_FOR_APPROVAL -> {
                validate(r);
                r.setLifecycleStatus(WorkflowLifecycleStatus.READY_FOR_APPROVAL);
                if (req.getNotes() != null) {
                    r.setApprovalNotes(req.getNotes());
                }
            }
            case APPROVED -> {
                if (current != WorkflowLifecycleStatus.READY_FOR_APPROVAL && current != WorkflowLifecycleStatus.VALIDATING && current != WorkflowLifecycleStatus.DRAFT) {
                    throw new BadRequestException("Workflow must be READY_FOR_APPROVAL, VALIDATING, or DRAFT before approval (current: " + current + ")");
                }
                validate(r);
                r.setLifecycleStatus(WorkflowLifecycleStatus.APPROVED);
                r.setApprovedBy(p.getEmail() != null ? p.getEmail() : String.valueOf(p.getId()));
                r.setApprovedAt(LocalDateTime.now());
                if (req.getNotes() != null) {
                    r.setApprovalNotes(req.getNotes());
                }
            }
            case PUBLISHED -> {
                if (current != WorkflowLifecycleStatus.APPROVED && current != WorkflowLifecycleStatus.PAUSED && current != WorkflowLifecycleStatus.DRAFT) {
                    throw new BadRequestException("Workflow must be APPROVED, PAUSED, or DRAFT to publish (current: " + current + ")");
                }
                validate(r);
                r.setLifecycleStatus(WorkflowLifecycleStatus.PUBLISHED);
                r.setStatus("ACTIVE");
                r.setEnabled(true);
                r.setPublishedAt(LocalDateTime.now());
            }
            case PAUSED -> {
                r.setLifecycleStatus(WorkflowLifecycleStatus.PAUSED);
                r.setStatus("PAUSED");
                r.setEnabled(false);
            }
            case RETIRED -> {
                r.setLifecycleStatus(WorkflowLifecycleStatus.RETIRED);
                r.setStatus("ARCHIVED");
                r.setEnabled(false);
            }
            case DRAFT -> {
                r.setLifecycleStatus(WorkflowLifecycleStatus.DRAFT);
                r.setStatus("DRAFT");
                r.setEnabled(false);
            }
            default -> throw new BadRequestException("Unsupported target lifecycle status: " + target);
        }

        return WorkflowResponse.from(ruleRepository.save(r));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> validateDefinition(WorkflowRequest q) {
        List<String> errors = new ArrayList<>();
        if (!catalog.supports(q.getEventType())) {
            errors.add("Unsupported workflow trigger: " + q.getEventType());
        }
        if (!catalog.supports(q.getActionType())) {
            errors.add("Unsupported workflow action: " + q.getActionType());
        }
        if (q.getPriority() == null || q.getPriority() < 0 || q.getPriority() > 1000) {
            errors.add("Priority must be between 0 and 1000");
        }
        errors.addAll(conditionEvaluator.validate(q.getConditions()));
        try {
            validateActionConfig(q.getActionConfig());
        } catch (BadRequestException ex) {
            errors.add(ex.getMessage());
        }

        return Map.of(
                "valid", errors.isEmpty(),
                "errors", errors
        );
    }

    @Transactional(readOnly = true)
    public Map<String, Object> validateWorkflow(UserPrincipal p, Long id) {
        AutomationRule r = findAuthorized(p, id);
        List<String> errors = new ArrayList<>();
        if (!catalog.supports(r.getEventType())) {
            errors.add("Unsupported workflow trigger: " + r.getEventType());
        }
        if (!catalog.supports(r.getActionType())) {
            errors.add("Unsupported workflow action: " + r.getActionType());
        }
        errors.addAll(conditionEvaluator.validate(r.getConditions()));
        try {
            validateActionConfig(r.getActionConfig());
        } catch (BadRequestException ex) {
            errors.add(ex.getMessage());
        }

        return Map.of(
                "workflowId", id,
                "version", r.getWorkflowVersion(),
                "valid", errors.isEmpty(),
                "errors", errors
        );
    }

    @Transactional(readOnly = true)
    public List<AutomationExecutionResponse> executions(UserPrincipal p, Long id) {
        findAuthorized(p, id);
        return executionRepository.findByRuleIdOrderByCreatedAtDesc(id).stream()
                .limit(100)
                .map(AutomationMapper::toExecutionResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AutomationExecutionResponse getExecution(UserPrincipal p, Long ruleId, Long executionId) {
        findAuthorized(p, ruleId);
        AutomationExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationExecution", "id", executionId));
        if (!ruleId.equals(execution.getRuleId())) {
            throw new ResourceNotFoundException("AutomationExecution", "id", executionId);
        }
        return AutomationMapper.toExecutionResponse(execution);
    }

    @Transactional
    public AutomationExecutionResponse retry(UserPrincipal p, Long ruleId, Long executionId) {
        AutomationRule r = findAuthorized(p, ruleId);
        if (!"ACTIVE".equalsIgnoreCase(r.getStatus()) && r.getLifecycleStatus() != WorkflowLifecycleStatus.PUBLISHED) {
            throw new BadRequestException("Only active workflows can be retried");
        }
        AutomationExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationExecution", "id", executionId));
        if (!ruleId.equals(execution.getRuleId())) {
            throw new ResourceNotFoundException("AutomationExecution", "id", executionId);
        }
        if (execution.getStatus() == ExecutionStatus.SUCCESS) {
            throw new BadRequestException("Successful executions cannot be retried");
        }

        execution.setStatus(ExecutionStatus.RETRYING);
        execution.setNextAttemptAt(LocalDateTime.now());
        execution.setClaimToken(null);
        execution.setClaimUntil(null);
        return AutomationMapper.toExecutionResponse(executionRepository.save(execution));
    }

    @Transactional
    public AutomationExecutionResponse cancelExecution(UserPrincipal p, Long ruleId, Long executionId) {
        findAuthorized(p, ruleId);
        AutomationExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationExecution", "id", executionId));
        if (!ruleId.equals(execution.getRuleId())) {
            throw new ResourceNotFoundException("AutomationExecution", "id", executionId);
        }

        if (execution.getStatus() != ExecutionStatus.PENDING && execution.getStatus() != ExecutionStatus.RETRYING) {
            throw new BadRequestException("Only PENDING or RETRYING executions can be cancelled (current: " + execution.getStatus() + ")");
        }

        execution.setStatus(ExecutionStatus.CANCELLED);
        execution.setFailureReason("Execution cancelled by user #" + p.getId());
        execution.setCompletedAt(LocalDateTime.now());
        execution.setClaimToken(null);
        execution.setClaimUntil(null);
        return AutomationMapper.toExecutionResponse(executionRepository.save(execution));
    }

    private AutomationRule findAuthorized(UserPrincipal p, Long id) {
        Optional<AutomationRule> direct = ruleRepository.findByIdAndOwnerUserId(id, p.getId());
        if (direct.isPresent()) {
            return direct.get();
        }

        AutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow", "id", id));

        if (p.getId().equals(rule.getOwnerUserId())) {
            return rule;
        }

        if (rule.getCompanyId() != null) {
            Set<Long> userCompanyIds = resolveUserCompanyIds(p);
            if (userCompanyIds.contains(rule.getCompanyId())) {
                return rule;
            }
        }

        throw new AccessDeniedException("You do not have access to this workflow");
    }

    private void assertCompanyAccess(UserPrincipal p, Long companyId) {
        Set<Long> companyIds = resolveUserCompanyIds(p);
        if (!companyIds.contains(companyId)) {
            throw new AccessDeniedException("User is not authorized for company #" + companyId);
        }
    }

    private Set<Long> resolveUserCompanyIds(UserPrincipal p) {
        if (companyMemberRepository.isEmpty()) return Collections.emptySet();
        try {
            List<CompanyMember> memberships = companyMemberRepository.get().findByUserId(p.getId());
            return memberships.stream()
                    .filter(cm -> cm.getStatus() == CompanyMemberStatus.ACTIVE)
                    .map(cm -> cm.getCompany().getId())
                    .collect(Collectors.toSet());
        } catch (Exception ex) {
            log.debug("Could not resolve company memberships for user #{}: {}", p.getId(), ex.getMessage());
            return Collections.emptySet();
        }
    }

    private void validate(WorkflowRequest q) {
        if (!catalog.supports(q.getEventType())) {
            throw new BadRequestException("Unsupported workflow trigger: " + q.getEventType());
        }
        if (!catalog.supports(q.getActionType())) {
            throw new BadRequestException("Unsupported workflow action: " + q.getActionType());
        }
        if (q.getPriority() == null || q.getPriority() < 0 || q.getPriority() > 1000) {
            throw new BadRequestException("Priority must be between 0 and 1000");
        }
        List<String> errors = conditionEvaluator.validate(q.getConditions());
        if (!errors.isEmpty()) {
            throw new BadRequestException(String.join("; ", errors));
        }
        validateActionConfig(q.getActionConfig());
    }

    private void validate(AutomationRule r) {
        if (!catalog.supports(r.getEventType()) || !catalog.supports(r.getActionType())) {
            throw new BadRequestException("Workflow uses an unsupported trigger or action");
        }
        List<String> errors = conditionEvaluator.validate(r.getConditions());
        if (!errors.isEmpty()) {
            throw new BadRequestException(String.join("; ", errors));
        }
        validateActionConfig(r.getActionConfig());
    }

    private void apply(AutomationRule r, WorkflowRequest q) {
        r.setName(q.getName());
        r.setDescription(q.getDescription());
        r.setEventType(q.getEventType());
        r.setActionType(q.getActionType());
        r.setConditions(q.getConditions());
        r.setActionConfig(q.getActionConfig());
        r.setPriority(q.getPriority());
        if (q.getDelayMinutes() != null) {
            r.setDelayMinutes(q.getDelayMinutes());
        }
    }

    private void validateActionConfig(String json) {
        if (json == null || json.isBlank()) return;
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isObject() || root.toString().length() > 16_384 || containsSecret(root, 0)) {
                throw new BadRequestException("actionConfig must be a non-sensitive JSON object");
            }
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("actionConfig must be valid JSON");
        }
    }

    private boolean containsSecret(JsonNode node, int depth) {
        if (depth > 5) return true;
        if (node.isObject()) {
            var fields = node.fields();
            while (fields.hasNext()) {
                var entry = fields.next();
                String key = entry.getKey().toLowerCase();
                if (key.contains("secret") || key.contains("password") || key.contains("token") ||
                    key.contains("authorization") || key.contains("apikey") || key.contains("accesskey")) {
                    return true;
                }
                if (containsSecret(entry.getValue(), depth + 1)) return true;
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                if (containsSecret(child, depth + 1)) return true;
            }
        }
        return false;
    }
}

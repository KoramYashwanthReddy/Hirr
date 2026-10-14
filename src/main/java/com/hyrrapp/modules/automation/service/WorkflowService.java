package com.hyrrapp.modules.automation.service;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.automation.dto.WorkflowRequest;
import com.hyrrapp.modules.automation.dto.WorkflowResponse;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.mapper.AutomationMapper;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
@Service @RequiredArgsConstructor
public class WorkflowService {
    private final AutomationRuleRepository ruleRepository; private final AutomationExecutionRepository executionRepository; private final WorkflowCatalog catalog; private final ConditionEvaluator conditionEvaluator; private final ObjectMapper objectMapper;
    @Transactional(readOnly = true) public List<WorkflowResponse> list(UserPrincipal p) { return ruleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(p.getId()).stream().map(WorkflowResponse::from).toList(); }
    @Transactional(readOnly = true) public WorkflowResponse get(UserPrincipal p, Long id) { return WorkflowResponse.from(find(p, id)); }
    @Transactional public WorkflowResponse create(UserPrincipal p, WorkflowRequest q) { validate(q); AutomationRule r = new AutomationRule(); apply(r, q); r.setOwnerUserId(p.getId()); r.setCreatedBy(p.getEmail()); r.setStatus("DRAFT"); r.setEnabled(false); r.setWorkflowVersion(1); return WorkflowResponse.from(ruleRepository.save(r)); }
    @Transactional public WorkflowResponse update(UserPrincipal p, Long id, WorkflowRequest q) { validate(q); AutomationRule r = find(p, id); if ("ACTIVE".equals(r.getStatus())) throw new BadRequestException("Active workflows are immutable; pause before editing"); if ("ARCHIVED".equals(r.getStatus())) throw new BadRequestException("Archived workflows cannot be changed"); apply(r, q); r.setWorkflowVersion((r.getWorkflowVersion() == null ? 1 : r.getWorkflowVersion()) + 1); return WorkflowResponse.from(ruleRepository.save(r)); }
    @Transactional public WorkflowResponse transition(UserPrincipal p, Long id, String target) { AutomationRule r = find(p, id); String current = r.getStatus() == null ? "DRAFT" : r.getStatus().toUpperCase(); if ("ARCHIVED".equals(current)) throw new BadRequestException("Archived workflows are terminal"); if ("ACTIVE".equals(target)) { validate(r); if ("DISABLED".equals(current)) throw new BadRequestException("Disabled workflows must be edited into a new draft before activation"); r.setEnabled(true); } else if (!List.of("PAUSED", "DISABLED", "ARCHIVED").contains(target)) throw new BadRequestException("Unsupported workflow transition"); else r.setEnabled(false); r.setStatus(target); return WorkflowResponse.from(ruleRepository.save(r)); }
    @Transactional(readOnly = true) public List<AutomationExecutionResponse> executions(UserPrincipal p, Long id) { AutomationRule r = find(p, id); return executionRepository.findByRuleIdOrderByCreatedAtDesc(id).stream().limit(100).map(AutomationMapper::toExecutionResponse).toList(); }
    @Transactional public AutomationExecutionResponse retry(UserPrincipal p, Long ruleId, Long executionId) { AutomationRule r = find(p, ruleId); if (!"ACTIVE".equalsIgnoreCase(r.getStatus())) throw new BadRequestException("Only active workflows can be retried"); var execution = executionRepository.findById(executionId).orElseThrow(() -> new ResourceNotFoundException("AutomationExecution", "id", executionId)); if (!ruleId.equals(execution.getRuleId())) throw new ResourceNotFoundException("AutomationExecution", "id", executionId); if (execution.getStatus() == ExecutionStatus.SUCCESS) throw new BadRequestException("Successful executions cannot be retried"); execution.setStatus(ExecutionStatus.RETRYING); execution.setNextAttemptAt(java.time.LocalDateTime.now()); execution.setClaimToken(null); execution.setClaimUntil(null); return AutomationMapper.toExecutionResponse(executionRepository.save(execution)); }
    private AutomationRule find(UserPrincipal p, Long id) { return ruleRepository.findByIdAndOwnerUserId(id, p.getId()).orElseThrow(() -> new ResourceNotFoundException("Workflow", "id", id)); }
    private void validate(WorkflowRequest q) { if (!catalog.supports(q.getEventType())) throw new BadRequestException("Unsupported workflow trigger: " + q.getEventType()); if (!catalog.supports(q.getActionType())) throw new BadRequestException("Unsupported workflow action: " + q.getActionType()); if (q.getPriority() == null || q.getPriority() < 0 || q.getPriority() > 1000) throw new BadRequestException("priority must be between 0 and 1000"); List<String> errors = conditionEvaluator.validate(q.getConditions()); if (!errors.isEmpty()) throw new BadRequestException(String.join("; ", errors)); validateActionConfig(q.getActionConfig()); }
    private void validate(AutomationRule r) { if (!catalog.supports(r.getEventType()) || !catalog.supports(r.getActionType())) throw new BadRequestException("Workflow uses an unsupported trigger or action"); List<String> errors = conditionEvaluator.validate(r.getConditions()); if (!errors.isEmpty()) throw new BadRequestException(String.join("; ", errors)); }
    private void apply(AutomationRule r, WorkflowRequest q) { r.setName(q.getName()); r.setDescription(q.getDescription()); r.setEventType(q.getEventType()); r.setActionType(q.getActionType()); r.setConditions(q.getConditions()); r.setActionConfig(q.getActionConfig()); r.setPriority(q.getPriority()); }
    private void validateActionConfig(String json) { if (json == null || json.isBlank()) return; try { JsonNode root = objectMapper.readTree(json); if (root == null || !root.isObject() || root.toString().length() > 16_384 || containsSecret(root, 0)) throw new BadRequestException("actionConfig must be a non-sensitive JSON object"); } catch (BadRequestException ex) { throw ex; } catch (Exception ex) { throw new BadRequestException("actionConfig must be valid JSON"); } }
    private boolean containsSecret(JsonNode node, int depth) { if (depth > 5) return true; if (node.isObject()) { var fields = node.fields(); while (fields.hasNext()) { var entry = fields.next(); String key = entry.getKey().toLowerCase(); if (key.contains("secret") || key.contains("password") || key.contains("token") || key.contains("authorization") || key.contains("apikey") || key.contains("accesskey")) return true; if (containsSecret(entry.getValue(), depth + 1)) return true; } } else if (node.isArray()) { for (JsonNode child : node) if (containsSecret(child, depth + 1)) return true; } return false; }
}

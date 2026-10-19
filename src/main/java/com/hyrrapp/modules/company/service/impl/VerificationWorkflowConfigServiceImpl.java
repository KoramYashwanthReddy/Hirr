package com.hyrrapp.modules.company.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationWorkflowDefinition;
import com.hyrrapp.modules.company.entity.VerificationWorkflowStageDefinition;
import com.hyrrapp.modules.company.entity.VerificationWorkflowVersion;
import com.hyrrapp.modules.company.repository.VerificationWorkflowDefinitionRepository;
import com.hyrrapp.modules.company.repository.VerificationWorkflowStageDefinitionRepository;
import com.hyrrapp.modules.company.repository.VerificationWorkflowVersionRepository;
import com.hyrrapp.modules.company.service.VerificationWorkflowConfigService;
import com.hyrrapp.modules.company.service.WorkflowApplicabilityEvaluator;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationWorkflowConfigServiceImpl implements VerificationWorkflowConfigService {

    public static final String STANDARD_WORKFLOW_KEY = "STANDARD_COMPANY_VERIFICATION";

    private final VerificationWorkflowDefinitionRepository definitionRepository;
    private final VerificationWorkflowVersionRepository versionRepository;
    private final VerificationWorkflowStageDefinitionRepository stageDefinitionRepository;
    private final ObjectMapper objectMapper;
    private final WorkflowApplicabilityEvaluator applicabilityEvaluator;

    @PostConstruct
    public void init() {
        try {
            ensureDefaultWorkflowInitialized();
        } catch (Exception e) {
            log.warn("Default verification workflow initialization skipped/deferred: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkflowConfigurationDto> getAllWorkflows() {
        List<VerificationWorkflowDefinition> defs = definitionRepository.findAll();
        return defs.stream().map(def -> toDto(def, null)).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowConfigurationDto getWorkflowById(Long id, Integer versionNumber) {
        VerificationWorkflowDefinition def = definitionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow definition not found: " + id));
        return toDto(def, versionNumber);
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowConfigurationDto getActiveWorkflow() {
        VerificationWorkflowVersion version = getActiveWorkflowVersionEntity();
        return toDto(version.getWorkflowDefinition(), version.getVersionNumber());
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationWorkflowVersion getActiveWorkflowVersionEntity() {
        VerificationWorkflowDefinition def = definitionRepository.findByWorkflowKey(STANDARD_WORKFLOW_KEY)
                .orElseGet(this::createDefaultWorkflowStructure);

        Integer activeVer = def.getActiveVersion() != null ? def.getActiveVersion() : 1;
        return versionRepository.findByWorkflowDefinitionIdAndVersionNumber(def.getId(), activeVer)
                .orElseThrow(() -> new ResourceNotFoundException("Active version " + activeVer + " not found for workflow " + STANDARD_WORKFLOW_KEY));
    }

    @Override
    @Transactional
    public WorkflowConfigurationDto createWorkflowDraft(CreateWorkflowDraftRequest request, String createdBy) {
        if (definitionRepository.existsByWorkflowKey(request.getWorkflowKey())) {
            throw new BadRequestException("Workflow key already exists: " + request.getWorkflowKey());
        }

        // Validate stages
        if (request.getStages() != null && !request.getStages().isEmpty()) {
            WorkflowValidationResultDto val = validateStageDefinitions(request.getStages());
            if (!val.isValid()) {
                throw new BadRequestException("Invalid workflow stage configuration: " + String.join("; ", val.getErrors()));
            }
        }

        VerificationWorkflowDefinition def = VerificationWorkflowDefinition.builder()
                .workflowKey(request.getWorkflowKey())
                .name(request.getName())
                .description(request.getDescription())
                .activeVersion(1)
                .status("DRAFT")
                .createdBy(createdBy)
                .build();
        def = definitionRepository.save(def);

        VerificationWorkflowVersion ver = VerificationWorkflowVersion.builder()
                .workflowDefinition(def)
                .versionNumber(1)
                .status("DRAFT")
                .changeSummary(request.getChangeSummary() != null ? request.getChangeSummary() : "Initial draft")
                .publishedBy(null)
                .publishedAt(null)
                .build();
        ver = versionRepository.save(ver);

        if (request.getStages() != null) {
            saveStageEntities(ver, request.getStages());
        }

        return toDto(def, 1);
    }

    @Override
    @Transactional
    public WorkflowConfigurationDto createNewVersionDraft(Long definitionId, String changeSummary, String createdBy) {
        VerificationWorkflowDefinition def = definitionRepository.findById(definitionId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow definition not found: " + definitionId));

        List<VerificationWorkflowVersion> versions = versionRepository.findByWorkflowDefinitionIdOrderByVersionNumberDesc(definitionId);
        int nextVersion = versions.isEmpty() ? 1 : versions.get(0).getVersionNumber() + 1;

        VerificationWorkflowVersion newVersion = VerificationWorkflowVersion.builder()
                .workflowDefinition(def)
                .versionNumber(nextVersion)
                .status("DRAFT")
                .changeSummary(changeSummary != null ? changeSummary : "Draft version " + nextVersion)
                .publishedBy(null)
                .publishedAt(null)
                .build();
        newVersion = versionRepository.save(newVersion);

        // Copy stages from previous active version
        Integer previousVerNum = def.getActiveVersion();
        Optional<VerificationWorkflowVersion> prevOpt = versions.stream()
                .filter(v -> v.getVersionNumber().equals(previousVerNum))
                .findFirst();

        if (prevOpt.isPresent()) {
            List<VerificationWorkflowStageDefinition> prevStages = prevOpt.get().getStages();
            List<VerificationWorkflowStageDefinition> clonedStages = new ArrayList<>();
            for (VerificationWorkflowStageDefinition s : prevStages) {
                clonedStages.add(VerificationWorkflowStageDefinition.builder()
                        .workflowVersion(newVersion)
                        .stageKey(s.getStageKey())
                        .stageName(s.getStageName())
                        .description(s.getDescription())
                        .displayOrder(s.getDisplayOrder())
                        .isMandatory(s.isMandatory())
                        .applicabilityRule(s.getApplicabilityRule())
                        .prerequisitesJson(s.getPrerequisitesJson())
                        .requiredFieldsJson(s.getRequiredFieldsJson())
                        .requiredEvidenceTypesJson(s.getRequiredEvidenceTypesJson())
                        .autoReview(s.isAutoReview())
                        .helpText(s.getHelpText())
                        .build());
            }
            stageDefinitionRepository.saveAll(clonedStages);
        }

        return toDto(def, nextVersion);
    }

    @Override
    @Transactional
    public WorkflowConfigurationDto updateVersionStages(Long versionId, List<WorkflowStageDefinitionDto> stages, String updatedBy) {
        VerificationWorkflowVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow version not found: " + versionId));

        if ("PUBLISHED".equalsIgnoreCase(version.getStatus())) {
            throw new BadRequestException("Published workflow versions are immutable. Create a new draft version to modify stages.");
        }

        WorkflowValidationResultDto val = validateStageDefinitions(stages);
        if (!val.isValid()) {
            throw new BadRequestException("Stage validation failed: " + String.join("; ", val.getErrors()));
        }

        stageDefinitionRepository.deleteByWorkflowVersionId(versionId);
        saveStageEntities(version, stages);
        version.setUpdatedAt(LocalDateTime.now());
        versionRepository.save(version);

        return toDto(version.getWorkflowDefinition(), version.getVersionNumber());
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowValidationResultDto validateWorkflowConfiguration(Long versionId) {
        VerificationWorkflowVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow version not found: " + versionId));

        List<WorkflowStageDefinitionDto> dtos = version.getStages().stream()
                .map(this::toStageDto)
                .collect(Collectors.toList());

        return validateStageDefinitions(dtos);
    }

    @Override
    public WorkflowValidationResultDto validateStageDefinitions(List<WorkflowStageDefinitionDto> stages) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (stages == null || stages.isEmpty()) {
            errors.add("Workflow configuration must contain at least one stage.");
            return WorkflowValidationResultDto.builder()
                    .valid(false)
                    .errors(errors)
                    .stageCount(0)
                    .mandatoryStageCount(0)
                    .build();
        }

        Set<String> keys = new HashSet<>();
        Set<Integer> orders = new HashSet<>();
        int mandatoryCount = 0;

        for (WorkflowStageDefinitionDto stage : stages) {
            if (stage.getStageKey() == null || stage.getStageKey().trim().isEmpty()) {
                errors.add("Stage key cannot be empty.");
            } else {
                String normalized = stage.getStageKey().trim().toUpperCase();
                if (!keys.add(normalized)) {
                    errors.add("Duplicate stage key detected: " + normalized);
                }
            }

            if (stage.getStageName() == null || stage.getStageName().trim().isEmpty()) {
                errors.add("Stage name cannot be empty for key: " + stage.getStageKey());
            }

            if (stage.getDisplayOrder() <= 0) {
                errors.add("Display order must be positive for stage: " + stage.getStageKey());
            } else if (!orders.add(stage.getDisplayOrder())) {
                errors.add("Duplicate display order detected: " + stage.getDisplayOrder());
            }

            if (!applicabilityEvaluator.supportsRule(stage.getApplicabilityRule())) {
                errors.add("Unsupported applicability rule for stage '" + stage.getStageKey() + "': " + stage.getApplicabilityRule());
            }

            if (stage.isMandatory()) {
                mandatoryCount++;
            }
        }

        if (mandatoryCount == 0) {
            errors.add("Workflow must have at least one mandatory stage.");
        }

        // Validate prerequisite existence
        for (WorkflowStageDefinitionDto stage : stages) {
            if (stage.getPrerequisiteStageKeys() != null) {
                for (String prereq : stage.getPrerequisiteStageKeys()) {
                    if (prereq == null || prereq.trim().isEmpty()) continue;
                    String normPrereq = prereq.trim().toUpperCase();
                    if (!keys.contains(normPrereq)) {
                        errors.add("Stage '" + stage.getStageKey() + "' references non-existent prerequisite: '" + normPrereq + "'");
                    }
                    if (normPrereq.equalsIgnoreCase(stage.getStageKey())) {
                        errors.add("Stage '" + stage.getStageKey() + "' cannot have itself as a prerequisite.");
                    }
                }
            }
        }

        // Cycle detection in prerequisites (Topological sorting / DFS)
        Map<String, List<String>> adj = new HashMap<>();
        for (WorkflowStageDefinitionDto stage : stages) {
            String key = stage.getStageKey() != null ? stage.getStageKey().trim().toUpperCase() : "";
            List<String> prereqs = stage.getPrerequisiteStageKeys() != null ?
                    stage.getPrerequisiteStageKeys().stream()
                            .filter(Objects::nonNull)
                            .map(String::trim)
                            .map(String::toUpperCase)
                            .filter(keys::contains)
                            .collect(Collectors.toList()) : Collections.emptyList();
            adj.put(key, prereqs);
        }

        Map<String, Integer> state = new HashMap<>(); // 0: unvisited, 1: visiting, 2: visited
        for (String node : adj.keySet()) {
            if (state.getOrDefault(node, 0) == 0) {
                if (hasCycleDfs(node, adj, state)) {
                    errors.add("Circular prerequisite dependency detected involving stage: " + node);
                    break;
                }
            }
        }

        boolean isValid = errors.isEmpty();
        return WorkflowValidationResultDto.builder()
                .valid(isValid)
                .errors(errors)
                .warnings(warnings)
                .stageCount(stages.size())
                .mandatoryStageCount(mandatoryCount)
                .build();
    }

    private boolean hasCycleDfs(String u, Map<String, List<String>> adj, Map<String, Integer> state) {
        state.put(u, 1); // grey
        for (String v : adj.getOrDefault(u, Collections.emptyList())) {
            int st = state.getOrDefault(v, 0);
            if (st == 1) {
                return true; // cycle!
            }
            if (st == 0 && hasCycleDfs(v, adj, state)) {
                return true;
            }
        }
        state.put(u, 2); // black
        return false;
    }

    @Override
    @Transactional
    public WorkflowConfigurationDto publishWorkflowVersion(Long versionId, PublishWorkflowVersionRequest request, String publishedBy) {
        VerificationWorkflowVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow version not found: " + versionId));

        WorkflowValidationResultDto val = validateWorkflowConfiguration(versionId);
        if (!val.isValid()) {
            throw new BadRequestException("Cannot publish invalid workflow: " + String.join("; ", val.getErrors()));
        }

        version.setStatus("PUBLISHED");
        version.setPublishedBy(publishedBy);
        version.setPublishedAt(LocalDateTime.now());
        if (request != null && request.getChangeSummary() != null) {
            version.setChangeSummary(request.getChangeSummary());
        }
        versionRepository.save(version);

        VerificationWorkflowDefinition def = version.getWorkflowDefinition();
        if (request == null || request.isMakeActive()) {
            def.setActiveVersion(version.getVersionNumber());
            def.setStatus("ACTIVE");
            definitionRepository.save(def);
        }

        return toDto(def, version.getVersionNumber());
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowConfigurationDto previewWorkflow(String companyType, String jurisdiction, String registrationType) {
        WorkflowConfigurationDto active = getActiveWorkflow();
        // Evaluate applicability rules on copy
        List<WorkflowStageDefinitionDto> previewStages = active.getStages().stream().map(s -> {
            WorkflowApplicabilityEvaluator.Evaluation evaluation = applicabilityEvaluator.evaluate(
                    s.getApplicabilityRule(), jurisdiction, null, registrationType);
            return WorkflowStageDefinitionDto.builder()
                    .id(s.getId())
                    .stageKey(s.getStageKey())
                    .stageName(s.getStageName())
                    .description(s.getDescription())
                    .displayOrder(s.getDisplayOrder())
                    .isMandatory(s.isMandatory() && evaluation.applicable())
                    .applicabilityRule(s.getApplicabilityRule())
                    .isApplicable(evaluation.applicable())
                    .applicabilityReason(evaluation.reason())
                    .prerequisiteStageKeys(s.getPrerequisiteStageKeys())
                    .requiredFields(s.getRequiredFields())
                    .requiredEvidenceTypes(s.getRequiredEvidenceTypes())
                    .autoReview(s.isAutoReview())
                    .helpText(s.getHelpText())
                    .build();
        }).collect(Collectors.toList());

        active.setStages(previewStages);
        return active;
    }

    @Override
    @Transactional
    public synchronized void ensureDefaultWorkflowInitialized() {
        Optional<VerificationWorkflowDefinition> existing = definitionRepository.findByWorkflowKey(STANDARD_WORKFLOW_KEY);
        if (existing.isEmpty()) {
            createDefaultWorkflowStructure();
        }
    }

    private VerificationWorkflowDefinition createDefaultWorkflowStructure() {
        log.info("Bootstrapping default 7-stage Verification Workflow: {}", STANDARD_WORKFLOW_KEY);

        VerificationWorkflowDefinition def = VerificationWorkflowDefinition.builder()
                .workflowKey(STANDARD_WORKFLOW_KEY)
                .name("Standard Enterprise Verification Workflow")
                .description("Authoritative 7-stage progressive company verification workflow for HirrApp recruitment authorization.")
                .activeVersion(1)
                .status("ACTIVE")
                .createdBy("system")
                .build();
        def = definitionRepository.save(def);

        VerificationWorkflowVersion ver = VerificationWorkflowVersion.builder()
                .workflowDefinition(def)
                .versionNumber(1)
                .status("PUBLISHED")
                .changeSummary("Initial release of standard 7-stage enterprise company onboarding workflow.")
                .publishedBy("system")
                .publishedAt(LocalDateTime.now())
                .build();
        ver = versionRepository.save(ver);

        List<VerificationWorkflowStageDefinition> stages = new ArrayList<>();

        // STAGE 1: Company Identity & Business Information
        stages.add(VerificationWorkflowStageDefinition.builder()
                .workflowVersion(ver)
                .stageKey("COMPANY_IDENTITY")
                .stageName("Company Identity & Business Information")
                .description("Verify legal company name, trade name, corporate structure, website, and industry category.")
                .displayOrder(1)
                .isMandatory(true)
                .applicabilityRule("ALL")
                .prerequisitesJson("[]")
                .requiredFieldsJson("[\"legalName\", \"tradeName\", \"website\", \"industryCategory\", \"businessType\"]")
                .requiredEvidenceTypesJson("[]")
                .autoReview(false)
                .helpText("Provide authoritative legal details as registered with statutory authorities.")
                .build());

        // STAGE 2: Business Registration & Legal Documents
        stages.add(VerificationWorkflowStageDefinition.builder()
                .workflowVersion(ver)
                .stageKey("BUSINESS_REGISTRATION")
                .stageName("Business Registration & Legal Documents")
                .description("Verify corporate registration number (CIN/LLPIN/Registration Number) and incorporation certificate.")
                .displayOrder(2)
                .isMandatory(true)
                .applicabilityRule("ALL")
                .prerequisitesJson("[\"COMPANY_IDENTITY\"]")
                .requiredFieldsJson("[\"registrationNumber\", \"incorporationDate\", \"issuingAuthority\"]")
                .requiredEvidenceTypesJson("[\"CERTIFICATE_OF_INCORPORATION\"]")
                .autoReview(false)
                .helpText("Upload valid statutory certificate of incorporation or trade license.")
                .build());

        // STAGE 3: Tax Identification & GSTIN (where applicable)
        stages.add(VerificationWorkflowStageDefinition.builder()
                .workflowVersion(ver)
                .stageKey("TAX_IDENTIFICATION")
                .stageName("Tax Identification & GSTIN")
                .description("Verify corporate PAN, Tax ID, and Goods and Services Tax Identification Number (where applicable).")
                .displayOrder(3)
                .isMandatory(false) // Conditional / optional
                .applicabilityRule("GST_REGISTERED")
                .prerequisitesJson("[\"COMPANY_IDENTITY\"]")
                .requiredFieldsJson("[\"taxId\", \"gstin\"]")
                .requiredEvidenceTypesJson("[\"TAX_REGISTRATION\"]")
                .autoReview(false)
                .helpText("Provide GSTIN for Indian corporate tax compliance; optional if exempt under statutory thresholds.")
                .build());

        // STAGE 4: Authorized Representative Verification
        stages.add(VerificationWorkflowStageDefinition.builder()
                .workflowVersion(ver)
                .stageKey("AUTHORIZED_REPRESENTATIVE")
                .stageName("Authorized Representative Verification")
                .description("Verify primary contact identity, executive title, and legal authorization to bind the company.")
                .displayOrder(4)
                .isMandatory(true)
                .applicabilityRule("ALL")
                .prerequisitesJson("[\"BUSINESS_REGISTRATION\"]")
                .requiredFieldsJson("[\"representativeName\", \"designation\", \"officialEmail\", \"authorizationType\"]")
                .requiredEvidenceTypesJson("[\"AUTHORIZATION_LETTER\"]")
                .autoReview(false)
                .helpText("Confirm executive authority to represent the organization on HirrApp.")
                .build());

        // STAGE 5: Business Address & Supporting Evidence
        stages.add(VerificationWorkflowStageDefinition.builder()
                .workflowVersion(ver)
                .stageKey("BUSINESS_ADDRESS")
                .stageName("Business Address & Supporting Evidence")
                .description("Verify registered headquarters address, physical operating presence, and utility/lease proof.")
                .displayOrder(5)
                .isMandatory(true)
                .applicabilityRule("ALL")
                .prerequisitesJson("[\"BUSINESS_REGISTRATION\"]")
                .requiredFieldsJson("[\"addressLine1\", \"city\", \"state\", \"country\", \"postalCode\"]")
                .requiredEvidenceTypesJson("[\"PROOF_OF_BUSINESS_ADDRESS\"]")
                .autoReview(false)
                .helpText("Submit utility bill, commercial lease agreement, or tax statement demonstrating physical operating location.")
                .build());

        // STAGE 6: Final Hirr Team Review
        stages.add(VerificationWorkflowStageDefinition.builder()
                .workflowVersion(ver)
                .stageKey("FINAL_REVIEW")
                .stageName("Final Hirr Team Review")
                .description("Comprehensive compliance inspection and background validation by Hirr Compliance Officers.")
                .displayOrder(6)
                .isMandatory(true)
                .applicabilityRule("ALL")
                .prerequisitesJson("[\"AUTHORIZED_REPRESENTATIVE\", \"BUSINESS_ADDRESS\"]")
                .requiredFieldsJson("[]")
                .requiredEvidenceTypesJson("[]")
                .autoReview(false)
                .helpText("Hirr compliance officers inspect evidence and cross-check statutory registers.")
                .build());

        // STAGE 7: Verification Decision & Company Activation
        stages.add(VerificationWorkflowStageDefinition.builder()
                .workflowVersion(ver)
                .stageKey("DECISION_ACTIVATION")
                .stageName("Verification Decision & Company Activation")
                .description("Formal adjudication, activation of corporate workspace, and unlocking recruitment access.")
                .displayOrder(7)
                .isMandatory(true)
                .applicabilityRule("ALL")
                .prerequisitesJson("[\"FINAL_REVIEW\"]")
                .requiredFieldsJson("[]")
                .requiredEvidenceTypesJson("[]")
                .autoReview(false)
                .helpText("Official approval resulting in platform verification badge and job posting entitlement.")
                .build());

        stageDefinitionRepository.saveAll(stages);
        return def;
    }

    private void saveStageEntities(VerificationWorkflowVersion version, List<WorkflowStageDefinitionDto> dtos) {
        List<VerificationWorkflowStageDefinition> list = new ArrayList<>();
        for (WorkflowStageDefinitionDto dto : dtos) {
            list.add(VerificationWorkflowStageDefinition.builder()
                    .workflowVersion(version)
                    .stageKey(dto.getStageKey().trim().toUpperCase())
                    .stageName(dto.getStageName())
                    .description(dto.getDescription())
                    .displayOrder(dto.getDisplayOrder())
                    .isMandatory(dto.isMandatory())
                    .applicabilityRule(dto.getApplicabilityRule() != null ? dto.getApplicabilityRule() : "ALL")
                    .prerequisitesJson(toJson(dto.getPrerequisiteStageKeys()))
                    .requiredFieldsJson(toJson(dto.getRequiredFields()))
                    .requiredEvidenceTypesJson(toJson(dto.getRequiredEvidenceTypes()))
                    .autoReview(dto.isAutoReview())
                    .helpText(dto.getHelpText())
                    .build());
        }
        stageDefinitionRepository.saveAll(list);
    }

    private WorkflowConfigurationDto toDto(VerificationWorkflowDefinition def, Integer verNumber) {
        List<VerificationWorkflowVersion> versions = versionRepository.findByWorkflowDefinitionIdOrderByVersionNumberDesc(def.getId());
        List<Integer> verNums = versions.stream().map(VerificationWorkflowVersion::getVersionNumber).collect(Collectors.toList());

        Integer targetVer = verNumber != null ? verNumber : def.getActiveVersion();
        VerificationWorkflowVersion targetVersion = versions.stream()
                .filter(v -> v.getVersionNumber().equals(targetVer))
                .findFirst()
                .orElse(versions.isEmpty() ? null : versions.get(0));

        List<WorkflowStageDefinitionDto> stageDtos = targetVersion != null ?
                targetVersion.getStages().stream().map(this::toStageDto).collect(Collectors.toList()) :
                Collections.emptyList();

        return WorkflowConfigurationDto.builder()
                .id(def.getId())
                .workflowKey(def.getWorkflowKey())
                .name(def.getName())
                .description(def.getDescription())
                .activeVersion(def.getActiveVersion())
                .status(def.getStatus())
                .selectedVersion(targetVersion != null ? targetVersion.getVersionNumber() : null)
                .versionStatus(targetVersion != null ? targetVersion.getStatus() : null)
                .changeSummary(targetVersion != null ? targetVersion.getChangeSummary() : null)
                .publishedBy(targetVersion != null ? targetVersion.getPublishedBy() : null)
                .publishedAt(targetVersion != null ? targetVersion.getPublishedAt() : null)
                .stages(stageDtos)
                .availableVersions(verNums)
                .build();
    }

    private WorkflowStageDefinitionDto toStageDto(VerificationWorkflowStageDefinition entity) {
        return WorkflowStageDefinitionDto.builder()
                .id(entity.getId())
                .stageKey(entity.getStageKey())
                .stageName(entity.getStageName())
                .description(entity.getDescription())
                .displayOrder(entity.getDisplayOrder())
                .isMandatory(entity.isMandatory())
                .applicabilityRule(entity.getApplicabilityRule())
                .prerequisiteStageKeys(fromJsonList(entity.getPrerequisitesJson()))
                .requiredFields(fromJsonList(entity.getRequiredFieldsJson()))
                .requiredEvidenceTypes(fromJsonList(entity.getRequiredEvidenceTypesJson()))
                .autoReview(entity.isAutoReview())
                .helpText(entity.getHelpText())
                .build();
    }

    private String toJson(List<String> list) {
        if (list == null) return "[]";
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> fromJsonList(String json) {
        if (json == null || json.trim().isEmpty()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}

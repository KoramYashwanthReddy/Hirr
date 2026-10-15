package com.hyrrapp.modules.company.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.AdminVerificationService;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.company.service.CompanyVerificationContractService;
import com.hyrrapp.modules.company.service.VerificationStateMachineService;
import com.hyrrapp.modules.company.service.VerificationWorkflowConfigService;
import com.hyrrapp.modules.company.service.WorkflowApplicabilityEvaluator;
import com.hyrrapp.modules.company.validation.CompanyVerificationValidator;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyVerificationContractServiceImpl implements CompanyVerificationContractService {

    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationStageRepository stageRepository;
    private final VerificationWorkflowVersionRepository workflowVersionRepository;
    private final VerificationWorkflowStageDefinitionRepository stageDefinitionRepository;
    private final VerificationDocumentRepository documentRepository;
    private final VerificationChangeRequestRepository changeRequestRepository;
    private final VerificationAuditEventRepository auditEventRepository;
    private final VerificationReviewRepository reviewRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final CompanyVerificationValidator validator;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final VerificationStateMachineService stateMachineService;
    private final VerificationWorkflowConfigService workflowConfigService;
    private final AdminVerificationService adminVerificationService;
    private final ObjectMapper objectMapper;
    private final WorkflowApplicabilityEvaluator applicabilityEvaluator;

    private static final Set<String> ALLOWED_CASE_SORT_FIELDS = Set.of(
            "submittedAt", "createdAt", "updatedAt", "caseNumber", "status", "priority"
    );

    @Override
    @Transactional(readOnly = true)
    public VerificationOverviewResponse getVerificationOverview(Long companyId, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);

        ActiveWorkflowCaseDto activeWorkflow = stateMachineService.getActiveWorkflowForCompany(effectiveCompanyId, userEmail);

        // Sanitize internal reviewer notes for company user view
        boolean isAdmin = isPlatformAdmin(user);
        List<StageExecutionDto> sanitizedStages = activeWorkflow.getStages().stream()
                .map(s -> sanitizeStageForViewer(s, isAdmin))
                .collect(Collectors.toList());

        return VerificationOverviewResponse.builder()
                .caseId(activeWorkflow.getCaseId())
                .caseNumber(activeWorkflow.getCaseNumber())
                .companyId(activeWorkflow.getCompanyId())
                .companyName(activeWorkflow.getCompanyName())
                .status(activeWorkflow.getStatus())
                .currentStageKey(activeWorkflow.getCurrentStageKey())
                .currentStageName(activeWorkflow.getCurrentStageName())
                .completionPercentage(activeWorkflow.getCompletionPercentage())
                .workflowVersionId(activeWorkflow.getWorkflowVersionId())
                .workflowVersionNumber(activeWorkflow.getWorkflowVersionNumber() != null ? activeWorkflow.getWorkflowVersionNumber() : 1)
                .workflowName(activeWorkflow.getWorkflowName())
                .submittedAt(activeWorkflow.getSubmittedAt())
                .completedAt(activeWorkflow.getCompletedAt())
                .priority(activeWorkflow.getPriority())
                .notes(isAdmin ? activeWorkflow.getNotes() : null) // internal case notes hidden from company view
                .rejectionReason(activeWorkflow.getRejectionReason())
                .decisionReason(activeWorkflow.getDecisionReason())
                .finalDecisionAt(activeWorkflow.getFinalDecisionAt())
                .reopenedAt(activeWorkflow.getReopenedAt())
                .reopenedBy(activeWorkflow.getReopenedBy())
                .reopenedReason(activeWorkflow.getReopenedReason())
                .isFullyApproved(activeWorkflow.isFullyApproved())
                .canSubmitFinalReview(activeWorkflow.isCanSubmitFinalReview())
                .outstandingRequirements(activeWorkflow.getOutstandingRequirements())
                .stages(sanitizedStages)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StageExecutionDto> getVerificationStages(Long companyId, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);
        ActiveWorkflowCaseDto workflow = stateMachineService.getActiveWorkflowForCompany(effectiveCompanyId, userEmail);

        boolean isAdmin = isPlatformAdmin(user);
        return workflow.getStages().stream()
                .map(s -> sanitizeStageForViewer(s, isAdmin))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public StageExecutionDto getVerificationStage(Long companyId, String stageKey, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);
        StageExecutionDto stage = stateMachineService.getStageDetails(effectiveCompanyId, stageKey, userEmail);
        return sanitizeStageForViewer(stage, isPlatformAdmin(user));
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationStageRequirementResponse getStageRequirements(Long companyId, String stageKey, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);

        CompanyVerificationCase vCase = caseRepository.findByCompanyId(effectiveCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found for company: " + effectiveCompanyId));

        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageKey(vCase.getId(), stageKey)
                .or(() -> {
                    try {
                        return stageRepository.findByVerificationCaseIdAndStageType(vCase.getId(), VerificationStageType.valueOf(stageKey.toUpperCase()));
                    } catch (Exception e) {
                        return Optional.empty();
                    }
                })
                .orElseThrow(() -> new ResourceNotFoundException("Stage not found: " + stageKey));
        List<String> prereqKeys = new ArrayList<>();
        List<String> missingPrereqKeys = new ArrayList<>();
        List<String> requiredFields = new ArrayList<>();
        List<String> requiredEvidence = new ArrayList<>();
        Map<String, String> validationRules = new HashMap<>();
        String[] instructions = new String[] { "Complete all required fields and upload supporting evidence before submitting." };

        if (vCase.getWorkflowVersionId() != null) {
            stageDefinitionRepository.findByWorkflowVersionIdAndStageKey(vCase.getWorkflowVersionId(), stage.getStageKey())
                    .ifPresent(def -> {
                        if (def.getPrerequisitesJson() != null) {
                            try {
                                prereqKeys.addAll(objectMapper.readValue(def.getPrerequisitesJson(), new TypeReference<List<String>>() {}));
                            } catch (Exception ignored) {}
                        }
                        if (def.getRequiredFieldsJson() != null) {
                            try {
                                requiredFields.addAll(objectMapper.readValue(def.getRequiredFieldsJson(), new TypeReference<List<String>>() {}));
                            } catch (Exception ignored) {}
                        }
                        if (def.getRequiredEvidenceTypesJson() != null) {
                            try {
                                requiredEvidence.addAll(objectMapper.readValue(def.getRequiredEvidenceTypesJson(), new TypeReference<List<String>>() {}));
                            } catch (Exception ignored) {}
                        }
                        if (StringUtils.hasText(def.getHelpText())) {
                            instructions[0] = def.getHelpText();
                        } else if (StringUtils.hasText(def.getDescription())) {
                            instructions[0] = def.getDescription();
                        }
                    });
        }

        // Evaluate missing prerequisites
        List<VerificationStage> caseStages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());
        for (String pKey : prereqKeys) {
            boolean satisfied = caseStages.stream()
                    .filter(s -> (s.getStageKey() != null && s.getStageKey().equalsIgnoreCase(pKey))
                            || (s.getStageType() != null && s.getStageType().name().equalsIgnoreCase(pKey)))
                    .anyMatch(s -> s.getStatus() == VerificationStageStatus.APPROVED || s.getStatus() == VerificationStageStatus.COMPLETED);
            if (!satisfied) {
                missingPrereqKeys.add(pKey);
            }
        }

        String stageKeyStr = stage.getStageKey() != null ? stage.getStageKey() : stage.getStageType().name();
        String stageNameStr = stage.getStageName() != null ? stage.getStageName() : formatEnumName(stage.getStageType().name());

        return VerificationStageRequirementResponse.builder()
                .stageKey(stageKeyStr)
                .stageName(stageNameStr)
                .description("Verification stage for " + stageNameStr)
                .sequenceOrder(stage.getSequence())
                .isMandatory(stage.isMandatory())
                .isApplicable(stage.isApplicable())
                .applicabilityReason(stage.getApplicabilityReason())
                .prerequisitesMet(missingPrereqKeys.isEmpty())
                .prerequisiteStageKeys(prereqKeys)
                .missingPrerequisiteKeys(missingPrereqKeys)
                .requiredFields(requiredFields)
                .requiredEvidenceTypes(requiredEvidence)
                .fieldValidationRules(validationRules)
                .instructions(instructions[0])
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyInformationResponse getCompanyInformation(Long companyId, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);

        Company company = companyRepository.findById(effectiveCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + effectiveCompanyId));

        return mapToCompanyInformationResponse(company);
    }

    @Override
    @Transactional
    public CompanyInformationResponse updateCompanyInformation(Long companyId, CompanyInformationUpdateRequest request, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);

        validator.validateCompanyInformation(request);

        Company company = companyRepository.findByIdForUpdate(effectiveCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + effectiveCompanyId));

        Set<String> changedFields = new TreeSet<>();
        recordChange(changedFields, "legalName", company.getLegalRegisteredName(), request.getLegalName());
        recordChange(changedFields, "displayName", company.getName(), request.getDisplayName() != null ? request.getDisplayName() : request.getLegalName());
        recordChange(changedFields, "businessRegistrationNumber", company.getBusinessRegistrationNo(), request.getBusinessRegistrationNumber());
        if (request.getTaxId() != null) recordChange(changedFields, "taxId", company.getTaxIdEin(), request.getTaxId());
        recordChange(changedFields, "companyType", company.getCompanyType(), request.getCompanyType());
        recordChange(changedFields, "country", company.getCountry(), request.getCountry());
        if (request.getStateOrRegion() != null) recordChange(changedFields, "stateOrRegion", company.getState(), request.getStateOrRegion());
        if (request.getCity() != null) recordChange(changedFields, "city", company.getCity(), request.getCity());
        if (request.getBusinessAddress() != null) recordChange(changedFields, "businessAddress", company.getAddress(), request.getBusinessAddress());
        if (request.getContactEmail() != null) recordChange(changedFields, "contactEmail", company.getContactEmail() != null ? company.getContactEmail() : company.getEmail(), request.getContactEmail());
        if (request.getContactPhone() != null) recordChange(changedFields, "contactPhone", company.getContactPhone() != null ? company.getContactPhone() : company.getPhone(), request.getContactPhone());
        if (request.getWebsiteUrl() != null) recordChange(changedFields, "websiteUrl", company.getWebsite(), request.getWebsiteUrl());
        if (request.getDescription() != null) recordChange(changedFields, "description", company.getDescription(), request.getDescription());
        if (request.getIndustry() != null) recordChange(changedFields, "industry", company.getIndustry(), request.getIndustry());
        if (request.getCompanySize() != null) recordChange(changedFields, "companySize", company.getCompanySize(), request.getCompanySize());
        if (!Objects.equals(company.getFoundedYear(), request.getFoundedYear()) && request.getFoundedYear() != null) changedFields.add("foundedYear");

        CompanyMember membership = companyMemberRepository.findByCompanyIdAndUserId(effectiveCompanyId, user.getId()).orElse(null);
        boolean companyAdmin = membership != null && membership.getRole() == CompanyRole.COMPANY_ADMIN;
        boolean platformAdmin = isPlatformAdmin(user);
        Set<String> protectedIdentityFields = Set.of("legalName", "businessRegistrationNumber", "taxId", "companyType", "country");
        if (companyAdmin && !platformAdmin && changedFields.stream().anyMatch(protectedIdentityFields::contains)) {
            throw new AccessDeniedException("Only a company owner may change legal identity and registration information.");
        }

        if (StringUtils.hasText(request.getTaxId())) {
            String cleanTaxId = request.getTaxId().trim().toUpperCase(Locale.ROOT);
            List<Company> conflicts = companyRepository.findConflictingTaxId(effectiveCompanyId, cleanTaxId);
            if (!conflicts.isEmpty()) {
                throw new BadRequestException("The provided tax identifier is already associated with an existing active company verification. If you believe this is an error, please contact support.");
            }
        }

        // Explicit DTO mapping prevents clients from binding server-controlled Company fields.
        company.setName(request.getDisplayName() != null ? request.getDisplayName() : request.getLegalName());
        company.setLegalRegisteredName(request.getLegalName());
        company.setBusinessRegistrationNo(request.getBusinessRegistrationNumber());
        if (request.getTaxId() != null) company.setTaxIdEin(request.getTaxId());
        company.setCompanyType(request.getCompanyType());
        company.setCountry(request.getCountry());
        if (request.getStateOrRegion() != null) company.setState(request.getStateOrRegion());
        if (request.getCity() != null) company.setCity(request.getCity());
        if (request.getBusinessAddress() != null) company.setAddress(request.getBusinessAddress());
        if (request.getContactEmail() != null) company.setContactEmail(request.getContactEmail());
        if (request.getContactPhone() != null) company.setContactPhone(request.getContactPhone());
        if (request.getWebsiteUrl() != null) company.setWebsite(request.getWebsiteUrl());
        if (request.getDescription() != null) company.setDescription(request.getDescription());
        if (request.getIndustry() != null) company.setIndustry(request.getIndustry());
        if (request.getCompanySize() != null) company.setCompanySize(request.getCompanySize());
        if (request.getFoundedYear() != null) company.setFoundedYear(request.getFoundedYear());

        Company savedCompany = companyRepository.save(company);

        caseRepository.findByCompanyId(effectiveCompanyId).ifPresent(vCase -> {
            if (!changedFields.isEmpty()) {
                String joinedFields = String.join(", ", changedFields);
                String safeFieldName = joinedFields.length() > 500 ? joinedFields.substring(0, 497) + "..." : joinedFields;
                auditEventRepository.save(VerificationAuditEvent.builder()
                        .verificationCase(vCase)
                        .eventCategory("FIELD_CHANGE")
                        .fieldName(safeFieldName)
                        .actorEmail(user.getEmail())
                        .actorId(user.getId())
                        .actorType(user.getRole() != null ? user.getRole().name() : "USER")
                        .action("COMPANY_INFORMATION_UPDATED")
                        .stage("COMPANY_INFORMATION")
                        .outcome("SUCCESS")
                        .isCompanyFacing(true)
                        .details("Changed fields: " + joinedFields
                                + "; workflowVersionId=" + boundWorkflowVersionId(vCase))
                        .build());
            }
            if (changedFields.contains("country") || changedFields.contains("taxId")) {
                reevaluateStageApplicability(vCase, savedCompany, user);
            }
        });

        return mapToCompanyInformationResponse(savedCompany);
    }

    @Override
    @Transactional
    public StageSubmissionResponse submitVerificationStage(Long companyId, String stageKey, StageSubmissionRequest request, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);

        CompanyVerificationCase vCase = caseRepository.findByCompanyId(effectiveCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found for company: " + effectiveCompanyId));

        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageKey(vCase.getId(), stageKey)
                .or(() -> {
                    try {
                        return stageRepository.findByVerificationCaseIdAndStageType(vCase.getId(), VerificationStageType.valueOf(stageKey.toUpperCase()));
                    } catch (Exception e) {
                        return Optional.empty();
                    }
                })
                .orElseThrow(() -> new ResourceNotFoundException("Stage not found: " + stageKey));
        if (!stageKey.equalsIgnoreCase(request.getStageKey())) {
            throw new BadRequestException("The submitted stage key does not match the requested workflow stage.");
        }

        // Fetch required fields and evidence definitions
        List<String> requiredFields = new ArrayList<>();
        List<String> requiredEvidence = new ArrayList<>();
        if (vCase.getWorkflowVersionId() != null) {
            stageDefinitionRepository.findByWorkflowVersionIdAndStageKey(vCase.getWorkflowVersionId(), stage.getStageKey())
                    .ifPresent(def -> {
                        if (def.getRequiredFieldsJson() != null) {
                            try {
                                requiredFields.addAll(objectMapper.readValue(def.getRequiredFieldsJson(), new TypeReference<List<String>>() {}));
                            } catch (Exception ignored) {}
                        }
                        if (def.getRequiredEvidenceTypesJson() != null) {
                            try {
                                requiredEvidence.addAll(objectMapper.readValue(def.getRequiredEvidenceTypesJson(), new TypeReference<List<String>>() {}));
                            } catch (Exception ignored) {}
                        }
                    });
        }

        // Count existing valid evidence documents
        int existingDocCount = documentRepository.findByVerificationStageId(stage.getId()).size();

        // Validate submission payload
        validator.validateStageSubmission(stageKey, request, requiredFields, requiredEvidence, existingDocCount);

        // Check for conflicting tax identifiers across active companies
        if ("TAX_IDENTIFICATION".equalsIgnoreCase(stageKey) && request.getStageData() != null) {
            Object idObj = request.getStageData().get("taxId");
            if (idObj == null || !StringUtils.hasText(String.valueOf(idObj))) {
                idObj = request.getStageData().get("gstin");
            }
            if (idObj != null && StringUtils.hasText(String.valueOf(idObj))) {
                String cleanTaxId = String.valueOf(idObj).trim().toUpperCase(Locale.ROOT);
                List<Company> conflicts = companyRepository.findConflictingTaxId(effectiveCompanyId, cleanTaxId);
                if (!conflicts.isEmpty()) {
                    throw new BadRequestException("The provided tax identifier is already associated with an existing active company verification. If you believe this is an error, please contact support.");
                }
            }
        }

        // Validate evidence document IDs if specified
        if (request.getEvidenceDocumentIds() != null && !request.getEvidenceDocumentIds().isEmpty()) {
            for (Long docId : request.getEvidenceDocumentIds()) {
                VerificationDocument doc = documentRepository.findById(docId)
                        .orElseThrow(() -> new BadRequestException("Referenced evidence document not found: " + docId));
                if (!doc.getVerificationCase().getId().equals(vCase.getId())) {
                    throw new BadRequestException("Document " + docId + " does not belong to this verification case.");
                }
                if ("QUARANTINED".equalsIgnoreCase(doc.getValidationStatus())) {
                    throw new BadRequestException("Document " + doc.getOriginalFileName() + " is quarantined and cannot be submitted as evidence.");
                }
                if (doc.getStatus() == VerificationDocumentStatus.REJECTED) {
                    throw new BadRequestException("Document " + doc.getOriginalFileName() + " has been rejected and must be replaced.");
                }
            }
        }

        // The contract endpoint may be called directly without a preceding UI start action.
        // Enter the normal state-machine transition before persisting data or submitting.
        if (stage.getStatus() == VerificationStageStatus.LOCKED
                || stage.getStatus() == VerificationStageStatus.NOT_STARTED
                || stage.getStatus() == VerificationStageStatus.AVAILABLE) {
            stateMachineService.startStage(effectiveCompanyId, stageKey, userEmail);
        }

        // Save stage data if provided
        if (request.getStageData() != null && !request.getStageData().isEmpty()) {
            String stageDataJson;
            try {
                stageDataJson = objectMapper.writeValueAsString(request.getStageData());
            } catch (Exception e) {
                throw new BadRequestException("Stage information could not be prepared. Review the fields and try again.");
            }
            stateMachineService.saveStageData(effectiveCompanyId, stageKey, stageDataJson, userEmail);
        }

        // Submit stage
        StageExecutionDto submittedStage = stateMachineService.submitStage(
                effectiveCompanyId,
                stageKey,
                request.getSubmissionNotes(),
                userEmail
        );

        // If AUTHORIZED_REPRESENTATIVE stage is submitted, sync primary contact details on Company
        if ("AUTHORIZED_REPRESENTATIVE".equalsIgnoreCase(stageKey) && request.getStageData() != null) {
            Company company = companyRepository.findById(effectiveCompanyId).orElse(null);
            if (company != null) {
                Map<String, Object> data = request.getStageData();
                if (data.get("representativeName") != null && StringUtils.hasText(String.valueOf(data.get("representativeName")))) {
                    company.setContactPersonName(String.valueOf(data.get("representativeName")).trim());
                }
                if (data.get("designation") != null && StringUtils.hasText(String.valueOf(data.get("designation")))) {
                    company.setContactJobTitle(String.valueOf(data.get("designation")).trim());
                }
                if (data.get("officialEmail") != null && StringUtils.hasText(String.valueOf(data.get("officialEmail")))) {
                    company.setContactEmail(String.valueOf(data.get("officialEmail")).trim());
                }
                Object phone = data.get("contactNumber") != null ? data.get("contactNumber") : data.get("contactPhone");
                if (phone != null && StringUtils.hasText(String.valueOf(phone))) {
                    company.setContactPhone(String.valueOf(phone).trim());
                }
                companyRepository.save(company);
            }
        }

        // If BUSINESS_ADDRESS stage is submitted, sync address details on Company
        if ("BUSINESS_ADDRESS".equalsIgnoreCase(stageKey) && request.getStageData() != null) {
            Company company = companyRepository.findById(effectiveCompanyId).orElse(null);
            if (company != null) {
                Map<String, Object> data = request.getStageData();
                String line1 = data.get("addressLine1") != null ? String.valueOf(data.get("addressLine1")).trim() : "";
                String line2 = data.get("addressLine2") != null ? String.valueOf(data.get("addressLine2")).trim() : "";
                String fullAddress = StringUtils.hasText(line2) ? line1 + ", " + line2 : line1;
                if (StringUtils.hasText(fullAddress)) {
                    company.setAddress(fullAddress);
                }
                if (data.get("city") != null && StringUtils.hasText(String.valueOf(data.get("city")))) {
                    company.setCity(String.valueOf(data.get("city")).trim());
                }
                if (data.get("state") != null && StringUtils.hasText(String.valueOf(data.get("state")))) {
                    company.setState(String.valueOf(data.get("state")).trim());
                }
                if (data.get("country") != null && StringUtils.hasText(String.valueOf(data.get("country")))) {
                    company.setCountry(String.valueOf(data.get("country")).trim());
                }
                companyRepository.save(company);
            }
        }

        return StageSubmissionResponse.builder()
                .stageKey(submittedStage.getStageKey())
                .stageName(submittedStage.getStageName())
                .status(submittedStage.getStatus())
                .submittedAt(submittedStage.getSubmittedAt() != null ? submittedStage.getSubmittedAt() : LocalDateTime.now())
                .submissionNotes(request.getSubmissionNotes())
                .autoApproved(submittedStage.getStatus().equals("COMPLETED") || submittedStage.getStatus().equals("APPROVED"))
                .message("Stage " + submittedStage.getStageName() + " has been successfully submitted for verification.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorrectionRequirementsResponse> getCorrectionRequirements(Long companyId, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);

        CompanyVerificationCase vCase = caseRepository.findByCompanyId(effectiveCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found for company: " + effectiveCompanyId));

        List<VerificationChangeRequest> changes = changeRequestRepository.findByVerificationCaseIdOrderByCreatedAtDesc(vCase.getId());

        boolean isReviewerOrAdmin = isPlatformAdmin(user);
        List<CorrectionRequirementsResponse> result = new ArrayList<>();
        for (VerificationChangeRequest c : changes) {
            List<String> fields = new ArrayList<>();
            if (StringUtils.hasText(c.getRequestedFields())) {
                String raw = c.getRequestedFields().trim();
                if (raw.startsWith("[") && raw.endsWith("]")) {
                    try {
                        fields = objectMapper.readValue(raw, new TypeReference<List<String>>() {});
                    } catch (Exception ignored) {}
                } else {
                    for (String part : raw.split(",")) {
                        if (StringUtils.hasText(part)) {
                            fields.add(part.trim());
                        }
                    }
                }
            }
            String reviewerDisplay = isReviewerOrAdmin && c.getRequestedBy() != null ? c.getRequestedBy().getEmail() : "Hirr Compliance Team";
            result.add(CorrectionRequirementsResponse.builder()
                    .id(c.getId())
                    .caseId(vCase.getId())
                    .stageKey(c.getStageType() != null ? c.getStageType().name() : "GENERAL")
                    .stageName(c.getStageType() != null ? formatEnumName(c.getStageType().name()) : "General Clarification")
                    .status(c.getStatus())
                    .category(c.getCategory())
                    .reason(c.getReason())
                    .requestedFields(fields)
                    .directives(c.getRequiredAction())
                    .documentId(c.getDocument() != null ? c.getDocument().getId() : null)
                    .documentName(c.getDocument() != null ? c.getDocument().getOriginalFileName() : null)
                    .companyResponse(c.getCompanyResponse())
                    .responseAt(c.getCompanyResponseAt())
                    .resolvedAt(c.getResolvedAt())
                    .requestedAt(c.getCreatedAt())
                    .requestedBy(reviewerDisplay)
                    .build());
        }
        return result;
    }

    @Override
    @Transactional
    public CorrectionRequirementsResponse respondToCorrection(Long companyId, Long changeRequestId, CorrectionResponseRequest request, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);

        CompanyVerificationCase vCase = caseRepository.findByCompanyId(effectiveCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found for company: " + effectiveCompanyId));

        VerificationChangeRequest changeRequest = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Correction request not found: " + changeRequestId));

        if (!changeRequest.getVerificationCase().getId().equals(vCase.getId())) {
            throw new AccessDeniedException("The specified correction request does not belong to your company's verification case.");
        }

        if ("RESOLVED".equalsIgnoreCase(changeRequest.getStatus()) || "CANCELLED".equalsIgnoreCase(changeRequest.getStatus())) {
            throw new BadRequestException("This correction request has already been " + changeRequest.getStatus().toLowerCase() + " and cannot be modified.");
        }

        changeRequest.setCompanyResponse(request.getResponse().trim());
        changeRequest.setCompanyResponseAt(LocalDateTime.now());
        if ("OPEN".equalsIgnoreCase(changeRequest.getStatus())) {
            changeRequest.setStatus("RESUBMITTED");
        }
        changeRequestRepository.save(changeRequest);

        String stageName = changeRequest.getStageType() != null ? changeRequest.getStageType().name() : "GENERAL";
        auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .action("CORRECTION_RESPONSE_SAVED")
                .actorEmail(user.getEmail())
                .actorId(user.getId())
                .actorType(user.getRole() != null ? user.getRole().name() : "USER")
                .stage(stageName)
                .details("Company response provided for correction request #" + changeRequestId + ": " + request.getResponse().trim())
                .correlationId(UUID.randomUUID().toString())
                .build());

        List<String> fields = new ArrayList<>();
        if (StringUtils.hasText(changeRequest.getRequestedFields())) {
            String raw = changeRequest.getRequestedFields().trim();
            if (raw.startsWith("[") && raw.endsWith("]")) {
                try {
                    fields = objectMapper.readValue(raw, new TypeReference<List<String>>() {});
                } catch (Exception ignored) {}
            } else {
                for (String part : raw.split(",")) {
                    if (StringUtils.hasText(part)) {
                        fields.add(part.trim());
                    }
                }
            }
        }

        boolean isReviewerOrAdmin = isPlatformAdmin(user);
        String reviewerDisplay = isReviewerOrAdmin && changeRequest.getRequestedBy() != null
                ? changeRequest.getRequestedBy().getEmail()
                : "Hirr Compliance Team";

        return CorrectionRequirementsResponse.builder()
                .id(changeRequest.getId())
                .caseId(vCase.getId())
                .stageKey(stageName)
                .stageName(formatEnumName(stageName))
                .status(changeRequest.getStatus())
                .category(changeRequest.getCategory())
                .reason(changeRequest.getReason())
                .directives(changeRequest.getRequiredAction())
                .requestedFields(fields)
                .documentId(changeRequest.getDocument() != null ? changeRequest.getDocument().getId() : null)
                .documentName(changeRequest.getDocument() != null ? changeRequest.getDocument().getOriginalFileName() : null)
                .companyResponse(changeRequest.getCompanyResponse())
                .responseAt(changeRequest.getCompanyResponseAt())
                .resolvedAt(changeRequest.getResolvedAt())
                .requestedAt(changeRequest.getCreatedAt())
                .requestedBy(reviewerDisplay)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceMetadataResponse> getPermittedEvidenceMetadata(Long companyId, String stageKey, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);

        List<VerificationDocument> docs = documentRepository.findByVerificationCaseCompanyIdOrderByUploadedAtDesc(effectiveCompanyId);

        return docs.stream()
                .filter(d -> {
                    if (!StringUtils.hasText(stageKey)) return true;
                    if (d.getVerificationStage() == null) return false;
                    String sName = d.getVerificationStage().getStageKey();
                    return sName.equalsIgnoreCase(stageKey);
                })
                .map(d -> {
                    boolean isAdmin = isPlatformAdmin(user);
                    return EvidenceMetadataResponse.builder()
                            .id(d.getId())
                            .caseId(d.getVerificationCase() != null ? d.getVerificationCase().getId() : null)
                            .companyId(effectiveCompanyId)
                            .stageKey(d.getVerificationStage() != null ? d.getVerificationStage().getStageKey() : null)
                            .documentType(d.getDocumentType() != null ? d.getDocumentType().name() : null)
                            .evidenceCategory(d.getEvidenceCategory() != null ? d.getEvidenceCategory()
                                    : (d.getDocumentType() != null ? formatEnumName(d.getDocumentType().name()) : "Supporting Document"))
                            .originalFileName(d.getOriginalFileName())
                            .storageReference(d.getStorageReference())
                            .mimeType(d.getMimeType())
                            .fileSize(d.getFileSize())
                            .formattedFileSize(formatFileSize(d.getFileSize()))
                            .checksum(d.getChecksum())
                            .validationStatus(d.getValidationStatus() != null ? d.getValidationStatus()
                                    : (d.getStatus() != null ? d.getStatus().name() : "PENDING"))
                            .status(d.getStatus() != null ? d.getStatus().name() : "PENDING")
                            .versionNumber(d.getVersionNumber())
                            .parentDocumentId(d.getParentDocumentId())
                            .archived(d.isArchived())
                            .uploadedAt(d.getUploadedAt())
                            .reviewedAt(d.getReviewedAt())
                            .reviewNotes(isAdmin ? d.getReviewNotes() : (d.getStatus() == VerificationDocumentStatus.CHANGES_REQUESTED ? d.getReviewNotes() : null))
                            .downloadUrl("/api/company-verification/documents/" + d.getId() + "/download")
                            .previewUrl("/api/company-verification/documents/" + d.getId() + "/preview")
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationHistoryResponse> getVerificationHistory(Long companyId, String userEmail) {
        User user = getUserByEmail(userEmail);
        Long effectiveCompanyId = resolveAndValidateCompanyId(companyId, user);
        boolean isReviewerOrAdmin = isPlatformAdmin(user);

        List<VerificationAuditEvent> events = auditEventRepository.findByVerificationCaseCompanyIdOrderByCreatedAtDesc(effectiveCompanyId);

        List<VerificationHistoryResponse> result = new ArrayList<>();
        for (VerificationAuditEvent e : events) {
            String actorDisplay = isReviewerOrAdmin || e.getActorEmail() == null || e.getActorEmail().equalsIgnoreCase(user.getEmail())
                    ? e.getActorEmail() : "Hirr Compliance Team";
            result.add(VerificationHistoryResponse.builder()
                    .id(e.getId())
                    .action(e.getAction())
                    .stageKey(e.getVerificationStage() != null ? e.getVerificationStage().getStageKey() : null)
                    .stageName(e.getVerificationStage() != null ? e.getVerificationStage().getStageName() : null)
                    .actorEmail(actorDisplay)
                    .actorType(e.getActorType() != null ? e.getActorType() : "SYSTEM")
                    .previousStatus(e.getPreviousStatus())
                    .newStatus(e.getNewStatus())
                    .reason(isReviewerOrAdmin ? e.getReason() : null)
                    .details(isReviewerOrAdmin ? e.getDetails() : null)
                    .correlationId(isReviewerOrAdmin ? e.getCorrelationId() : null)
                    .createdAt(e.getCreatedAt())
                    .build());
        }
        return result;
    }

    @Override
    @Transactional
    public StageExecutionDto recordReviewerDecision(Long caseId, String stageKey, StageDecisionRequest request, String reviewerEmail) {
        User reviewer = getUserByEmail(reviewerEmail);
        if (!isPlatformAdmin(reviewer)) {
            throw new AccessDeniedException("Access denied: Reviewer permissions required to record decisions");
        }

        validator.validateReviewerDecision(request, "UNDER_REVIEW");

        // Map decision
        String rawDecision = request.getDecision().toUpperCase();
        String mappedAction;
        if (rawDecision.contains("APPROVE")) {
            mappedAction = "APPROVE";
        } else if (rawDecision.contains("REJECT")) {
            mappedAction = "REJECT";
        } else {
            mappedAction = "REQUEST_CHANGES";
        }

        String reason = StringUtils.hasText(request.getReviewerReason())
                ? request.getReviewerReason()
                : (StringUtils.hasText(request.getCorrectionExplanation()) ? request.getCorrectionExplanation() : "Correction requested by compliance reviewer.");

        String reqAction = StringUtils.hasText(request.getRequiredAction())
                ? request.getRequiredAction()
                : (StringUtils.hasText(request.getCorrectionExplanation()) ? request.getCorrectionExplanation() : reason);

        StageReviewDecisionRequest decisionDto = StageReviewDecisionRequest.builder()
                .decision(mappedAction)
                .notes(request.getInternalNotes())
                .reason(reason)
                .requiredAction(reqAction)
                .category(request.getCategory())
                .requestedFields(request.getRequestedFields())
                .documentId(request.getDocumentId())
                .build();

        return stateMachineService.reviewStage(caseId, stageKey, decisionDto, reviewerEmail);
    }

    @Override
    @Transactional
    public void requestReviewerClarification(Long caseId, ClarificationRequest request, String reviewerEmail) {
        User reviewer = getUserByEmail(reviewerEmail);
        if (!isPlatformAdmin(reviewer)) {
            throw new AccessDeniedException("Access denied: Reviewer permissions required to request clarification");
        }

        validator.validateClarificationRequest(request);

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        VerificationStageType stageType;
        try {
            stageType = VerificationStageType.valueOf(request.getStageKey().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("The clarification request references an unsupported verification stage key: " + request.getStageKey());
        }

        String fieldsJson = null;
        if (request.getAffectedFields() != null && !request.getAffectedFields().isEmpty()) {
            try {
                fieldsJson = objectMapper.writeValueAsString(request.getAffectedFields());
            } catch (Exception ignored) {}
        }

        VerificationChangeRequest changeRequest = VerificationChangeRequest.builder()
                .verificationCase(vCase)
                .stageType(stageType)
                .category(request.getCategory())
                .reason(request.getMessage())
                .requiredAction(request.getMessage())
                .requestedFields(fieldsJson)
                .status("OPEN")
                .requestedBy(reviewer)
                .build();

        changeRequestRepository.save(changeRequest);

        // Update case status to ACTION_REQUIRED
        vCase.setStatus(VerificationCaseStatus.ACTION_REQUIRED);
        caseRepository.save(vCase);

        auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .action("CLARIFICATION_REQUESTED")
                .actorEmail(reviewer.getEmail())
                .actorId(reviewer.getId())
                .actorType(reviewer.getRole() != null ? reviewer.getRole().name() : "ADMIN")
                .reason(request.getMessage())
                .details("Reviewer clarification requested for stage " + request.getStageKey() + " in category " + request.getCategory())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<VerificationCaseResponse> getReviewerCases(
            VerificationCaseStatus status,
            VerificationStageType stage,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir,
            String reviewerEmail) {

        User reviewer = getUserByEmail(reviewerEmail);
        if (!isPlatformAdmin(reviewer)) {
            throw new AccessDeniedException("Access denied: Reviewer permissions required to browse verification cases");
        }

        validator.validatePaginationAndSorting(page, size, sortBy, sortDir, ALLOWED_CASE_SORT_FIELDS);

        Sort sort = sortDir.equalsIgnoreCase("ASC") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        return adminVerificationService.searchVerificationCases(status, stage, search, pageable);
    }

    private Long resolveAndValidateCompanyId(Long requestedCompanyId, User user) {
        if (isPlatformAdmin(user)) {
            if (requestedCompanyId != null) {
                return requestedCompanyId;
            }
            throw new BadRequestException("Platform administrators must specify a valid companyId");
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();
        if (memberships.isEmpty()) {
            throw new ResourceNotFoundException("No company association found for user: " + user.getEmail());
        }

        CompanyMember selectedMembership = requestedCompanyId == null
                ? memberships.get(0)
                : memberships.stream()
                    .filter(member -> requestedCompanyId.equals(member.getCompany().getId()))
                    .findFirst()
                    .orElseThrow(() -> new AccessDeniedException("Access denied: you do not have an active membership for the requested company"));
        Long userCompanyId = selectedMembership.getCompany().getId();
        companyAccessPolicyService.enforceVerificationAccess(userCompanyId, user.getEmail());
        if (selectedMembership.getRole() != CompanyRole.COMPANY_OWNER
                && selectedMembership.getRole() != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Access denied: only company owners and admins may access verification management");
        }
        if (requestedCompanyId != null && !requestedCompanyId.equals(userCompanyId)) {
            log.warn("Security Alert: User {} attempted to access company {} while belonging to company {}",
                    user.getEmail(), requestedCompanyId, userCompanyId);
            throw new AccessDeniedException("Access denied: You do not have permission to access company " + requestedCompanyId);
        }

        Company company = companyRepository.findById(userCompanyId)
                .orElseThrow(() -> new AccessDeniedException("Access denied: company is unavailable"));
        if (Boolean.TRUE.equals(company.getDeleted())
                || "DELETED".equalsIgnoreCase(company.getStatus())
                || "SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new AccessDeniedException("Access denied: company is not active");
        }

        return userCompanyId;
    }

    private void reevaluateStageApplicability(CompanyVerificationCase vCase, Company company, User actor) {
        VerificationWorkflowVersion version = resolveBoundWorkflowVersion(vCase);
        List<VerificationWorkflowStageDefinition> definitions = stageDefinitionRepository
                .findByWorkflowVersionIdOrderByDisplayOrderAsc(version.getId());
        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());

        for (VerificationWorkflowStageDefinition definition : definitions) {
            VerificationStage stage = stages.stream()
                    .filter(candidate -> definition.getStageKey().equalsIgnoreCase(candidate.getStageKey()))
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException("The bound workflow stage is missing from this verification case."));
            WorkflowApplicabilityEvaluator.Evaluation evaluation = applicabilityEvaluator.evaluate(
                    definition.getApplicabilityRule(), company.getCountry(), company.getTaxIdEin(), null);
            boolean previousApplicability = stage.isApplicable();
            VerificationStageStatus previousStatus = stage.getStatus();
            if (previousApplicability == evaluation.applicable()) {
                stage.setApplicabilityReason(evaluation.reason());
                continue;
            }

            stage.setApplicable(evaluation.applicable());
            stage.setApplicabilityReason(evaluation.reason());
            if (!evaluation.applicable()) {
                if (isUnstartedStage(previousStatus)) stage.setStatus(VerificationStageStatus.NOT_APPLICABLE);
            } else if (previousStatus == VerificationStageStatus.NOT_APPLICABLE) {
                boolean prerequisitesMet = arePrerequisitesMet(definition, stages);
                stage.setStatus(StringUtils.hasText(stage.getStageData()) && prerequisitesMet
                        ? VerificationStageStatus.IN_PROGRESS
                        : (prerequisitesMet ? VerificationStageStatus.NOT_STARTED : VerificationStageStatus.LOCKED));
            }
            stageRepository.save(stage);
            auditEventRepository.save(VerificationAuditEvent.builder()
                    .verificationCase(vCase)
                    .verificationStage(stage)
                    .actorEmail(actor.getEmail())
                    .actorId(actor.getId())
                    .actorType(actor.getRole() != null ? actor.getRole().name() : "USER")
                    .action("STAGE_APPLICABILITY_REEVALUATED")
                    .stage(stage.getStageKey())
                    .previousStatus(previousStatus != null ? previousStatus.name() : null)
                    .newStatus(stage.getStatus() != null ? stage.getStatus().name() : null)
                    .details("Applicability changed from " + previousApplicability + " to " + evaluation.applicable()
                            + "; workflowVersionId=" + version.getId()
                            + "; prior completed/reviewed status and evidence were preserved where present.")
                    .build());
        }
    }

    private VerificationWorkflowVersion resolveBoundWorkflowVersion(CompanyVerificationCase vCase) {
        Long versionId = boundWorkflowVersionId(vCase);
        if (versionId == null) return workflowConfigService.getActiveWorkflowVersionEntity();
        return workflowVersionRepository.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("The verification case's bound workflow version is unavailable."));
    }

    private Long boundWorkflowVersionId(CompanyVerificationCase vCase) {
        if (vCase.getWorkflowVersionId() != null) return vCase.getWorkflowVersionId();
        return vCase.getWorkflowVersion() != null ? vCase.getWorkflowVersion().getId() : null;
    }

    private boolean arePrerequisitesMet(VerificationWorkflowStageDefinition definition, List<VerificationStage> stages) {
        if (!StringUtils.hasText(definition.getPrerequisitesJson())) return true;
        List<String> prerequisiteKeys;
        try {
            prerequisiteKeys = objectMapper.readValue(definition.getPrerequisitesJson(), new TypeReference<List<String>>() {});
        } catch (Exception e) {
            throw new BadRequestException("The bound workflow has invalid prerequisite configuration for stage " + definition.getStageKey() + ".");
        }
        for (String prerequisiteKey : prerequisiteKeys) {
            VerificationStage prerequisite = stages.stream()
                    .filter(candidate -> prerequisiteKey.equalsIgnoreCase(candidate.getStageKey()))
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException("The bound workflow references a missing prerequisite stage."));
            if (prerequisite.getStatus() != VerificationStageStatus.APPROVED
                    && prerequisite.getStatus() != VerificationStageStatus.COMPLETED
                    && prerequisite.getStatus() != VerificationStageStatus.NOT_REQUIRED
                    && prerequisite.getStatus() != VerificationStageStatus.NOT_APPLICABLE) {
                return false;
            }
        }
        return true;
    }

    private boolean isUnstartedStage(VerificationStageStatus status) {
        return status == VerificationStageStatus.LOCKED || status == VerificationStageStatus.NOT_STARTED
                || status == VerificationStageStatus.AVAILABLE || status == VerificationStageStatus.NOT_APPLICABLE;
    }

    private void recordChange(Set<String> changedFields, String field, String before, String after) {
        if (!Objects.equals(before, after)) changedFields.add(field);
    }

    private User getUserByEmail(String email) {
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
        if (!user.isActive()) {
            throw new AccessDeniedException("Access denied: the user account is inactive.");
        }
        return user;
    }

    private boolean isPlatformAdmin(User user) {
        if (user == null || user.getRole() == null) return false;
        Role role = user.getRole();
        return role == Role.ADMIN || role == Role.SUPER_ADMIN;
    }

    private StageExecutionDto sanitizeStageForViewer(StageExecutionDto stage, boolean isReviewer) {
        if (isReviewer || stage == null) {
            return stage;
        }

        // Preserve only applicant-visible feedback; reviewer identity and internal review content are private.
        List<Map<String, Object>> sanitizedReviews = new ArrayList<>();
        if (stage.getReviews() != null) {
            for (Map<String, Object> r : stage.getReviews()) {
                if (r.get("applicantFeedback") != null || r.get("createdAt") != null) {
                    Map<String, Object> copy = new HashMap<>();
                    copy.put("applicantFeedback", r.get("applicantFeedback"));
                    copy.put("createdAt", r.get("createdAt"));
                    sanitizedReviews.add(copy);
                }
            }
        }

        return StageExecutionDto.builder()
                .id(stage.getId())
                .stageKey(stage.getStageKey())
                .stageName(stage.getStageName())
                .description(stage.getDescription())
                .sequenceOrder(stage.getSequenceOrder())
                .status(stage.getStatus())
                .isMandatory(stage.isMandatory())
                .isApplicable(stage.isApplicable())
                .applicabilityReason(stage.getApplicabilityReason())
                .prerequisitesMet(stage.isPrerequisitesMet())
                .prerequisiteStageKeys(stage.getPrerequisiteStageKeys())
                .missingPrerequisiteKeys(stage.getMissingPrerequisiteKeys())
                .requiredFields(stage.getRequiredFields())
                .requiredEvidenceTypes(stage.getRequiredEvidenceTypes())
                .submittedAt(stage.getSubmittedAt())
                .reviewedAt(stage.getReviewedAt())
                .reviewNotes(null) // scrub internal notes
                .reviewerName(null) // do not disclose internal reviewer name to applicant
                .stageData(stage.getStageData())
                .stageDataMap(stage.getStageDataMap())
                .canStart(stage.isCanStart())
                .canSubmit(stage.isCanSubmit())
                .evidenceMetadata(stage.getEvidenceMetadata())
                .reviews(sanitizedReviews)
                .build();
    }

    private CompanyInformationResponse mapToCompanyInformationResponse(Company company) {
        List<String> missingRequiredFields = new ArrayList<>();
        if (!StringUtils.hasText(company.getLegalRegisteredName()) && !StringUtils.hasText(company.getName())) missingRequiredFields.add("legalName");
        if (!StringUtils.hasText(company.getBusinessRegistrationNo())) missingRequiredFields.add("businessRegistrationNumber");
        if (!StringUtils.hasText(company.getCompanyType())) missingRequiredFields.add("companyType");
        if (!StringUtils.hasText(company.getCountry())) missingRequiredFields.add("country");
        if (!StringUtils.hasText(company.getContactEmail()) && !StringUtils.hasText(company.getEmail())) missingRequiredFields.add("contactEmail");
        int profileCompletion = (5 - missingRequiredFields.size()) * 20;
        return CompanyInformationResponse.builder()
                .companyId(company.getId())
                .legalName(company.getLegalRegisteredName() != null ? company.getLegalRegisteredName() : company.getName())
                .displayName(company.getName())
                .businessRegistrationNumber(company.getBusinessRegistrationNo())
                .taxId(company.getTaxIdEin())
                .companyType(company.getCompanyType())
                .industry(company.getIndustry())
                .companySize(company.getCompanySize())
                .foundedYear(company.getFoundedYear())
                .country(company.getCountry())
                .stateOrRegion(company.getState())
                .city(company.getCity())
                .postalCode(null)
                .businessAddress(company.getAddress())
                .contactEmail(company.getContactEmail() != null ? company.getContactEmail() : company.getEmail())
                .contactPhone(company.getContactPhone() != null ? company.getContactPhone() : company.getPhone())
                .websiteUrl(company.getWebsite())
                .description(company.getDescription())
                .verificationStatus(company.getVerificationStatus() != null ? company.getVerificationStatus() : "UNVERIFIED")
                .updatedAt(company.getUpdatedAt() != null ? company.getUpdatedAt() : company.getCreatedAt())
                .profileCompletionPercentage(profileCompletion)
                .missingRequiredFields(missingRequiredFields)
                .build();
    }

    private String formatEnumName(String name) {
        if (name == null) return "";
        return Arrays.stream(name.split("_"))
                .map(w -> w.isEmpty() ? "" : Character.toUpperCase(w.charAt(0)) + w.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        char pre = "KMGTPE".charAt(exp - 1);
        return String.format(Locale.US, "%.1f %sB", bytes / Math.pow(1024, exp), pre);
    }
}

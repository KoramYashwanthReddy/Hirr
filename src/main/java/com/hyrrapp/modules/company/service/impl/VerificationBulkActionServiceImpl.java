package com.hyrrapp.modules.company.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationBulkItemResultRepository;
import com.hyrrapp.modules.company.repository.VerificationBulkOperationRepository;
import com.hyrrapp.modules.company.security.VerificationPermission;
import com.hyrrapp.modules.company.security.VerificationSecurityService;
import com.hyrrapp.modules.company.service.VerificationBulkActionService;
import com.hyrrapp.modules.company.service.VerificationBulkItemExecutor;
import com.hyrrapp.modules.company.service.VerificationBulkItemExecutor.ItemExecutionResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;

@Slf4j
@Service
public class VerificationBulkActionServiceImpl implements VerificationBulkActionService {

    public static final int MAX_BATCH_SIZE = 100;

    private final UserRepository userRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationBulkOperationRepository bulkOperationRepository;
    private final VerificationBulkItemResultRepository bulkItemResultRepository;
    private final VerificationBulkItemExecutor itemExecutor;
    private final ObjectMapper objectMapper;
    private final VerificationSecurityService verificationSecurity;

    @Autowired
    public VerificationBulkActionServiceImpl(
            UserRepository userRepository,
            CompanyVerificationCaseRepository caseRepository,
            VerificationBulkOperationRepository bulkOperationRepository,
            VerificationBulkItemResultRepository bulkItemResultRepository,
            VerificationBulkItemExecutor itemExecutor,
            ObjectMapper objectMapper,
            VerificationSecurityService verificationSecurity) {
        this.userRepository = userRepository;
        this.caseRepository = caseRepository;
        this.bulkOperationRepository = bulkOperationRepository;
        this.bulkItemResultRepository = bulkItemResultRepository;
        this.itemExecutor = itemExecutor;
        this.objectMapper = objectMapper;
        this.verificationSecurity = verificationSecurity;
    }

    public VerificationBulkActionServiceImpl(
            UserRepository userRepository,
            CompanyVerificationCaseRepository caseRepository,
            VerificationBulkOperationRepository bulkOperationRepository,
            VerificationBulkItemResultRepository bulkItemResultRepository,
            VerificationBulkItemExecutor itemExecutor,
            ObjectMapper objectMapper) {
        this(userRepository, caseRepository, bulkOperationRepository, bulkItemResultRepository, itemExecutor, objectMapper, null);
    }

    @Override
    @Transactional
    public BulkOperationResponse executeBulkAction(BulkActionRequest request, String adminEmail) {
        User admin = getAdminOrThrow(adminEmail);
        validateBulkActionRequest(request);

        // RBAC enforcement per bulk action type
        if (verificationSecurity != null) {
            switch (request.getAction()) {
                case APPROVE -> verificationSecurity.enforcePermission(VerificationPermission.BULK_APPROVE);
                case REJECT -> verificationSecurity.enforcePermission(VerificationPermission.BULK_REJECT);
                case REQUEST_CORRECTIONS -> verificationSecurity.enforcePermission(VerificationPermission.BULK_REQUEST_CHANGES);
                case ASSIGN_REVIEWER, REASSIGN_REVIEWER -> verificationSecurity.enforcePermission(VerificationPermission.BULK_ASSIGN);
                case ESCALATE -> verificationSecurity.enforcePermission(VerificationPermission.ESCALATION_MANAGE);
                case EXPORT -> verificationSecurity.enforcePermission(VerificationPermission.REPORTS_EXPORT);
            }
        }

        // Check Idempotency
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isBlank()) {
            String idempKey = request.getIdempotencyKey().trim();
            Optional<VerificationBulkOperation> existing = bulkOperationRepository
                    .findByIdempotencyKeyAndInitiatedByEmail(idempKey, admin.getEmail());
            if (existing.isPresent()) {
                log.info("Idempotent replay detected for key '{}' initiated by '{}'", idempKey, admin.getEmail());
                return mapToResponse(existing.get(), true);
            }
        }

        // Validate target reviewer if assigning
        User targetReviewer = null;
        if (request.getAction() == VerificationBulkActionType.ASSIGN_REVIEWER ||
                request.getAction() == VerificationBulkActionType.REASSIGN_REVIEWER) {
            if (request.getTargetReviewerUserId() == null) {
                throw new BadRequestException("Target reviewer ID is required for reviewer assignment operations");
            }
            targetReviewer = userRepository.findById(request.getTargetReviewerUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Target reviewer not found: " + request.getTargetReviewerUserId()));

            if (targetReviewer.getRole() != Role.ADMIN && targetReviewer.getRole() != Role.SUPER_ADMIN && targetReviewer.getRole() != Role.MODERATOR) {
                throw new BadRequestException("Selected user is not an authorized verification reviewer");
            }
        }

        // Deduplicate case IDs
        List<Long> distinctCaseIds = request.getCaseIds().stream().distinct().toList();
        if (distinctCaseIds.size() > MAX_BATCH_SIZE) {
            throw new BadRequestException("Batch size exceeds maximum limit of " + MAX_BATCH_SIZE + " items");
        }

        String operationId = "BOP-" + UUID.randomUUID();
        String paramsJson = serializeParams(request);

        VerificationBulkOperation bulkOp = VerificationBulkOperation.builder()
                .operationId(operationId)
                .action(request.getAction())
                .initiatedBy(admin)
                .initiatedByEmail(admin.getEmail())
                .status(VerificationBulkOperationStatus.PROCESSING)
                .totalItems(distinctCaseIds.size())
                .processedItems(0)
                .successfulItems(0)
                .failedItems(0)
                .skippedItems(0)
                .actionParamsJson(paramsJson)
                .idempotencyKey(request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null)
                .createdAt(LocalDateTime.now())
                .build();

        bulkOp = bulkOperationRepository.save(bulkOp);

        int successful = 0;
        int failed = 0;
        int skipped = 0;
        List<VerificationBulkItemResult> itemResults = new ArrayList<>();

        for (Long caseId : distinctCaseIds) {
            ItemExecutionResult result = itemExecutor.processSingleCase(caseId, request, admin, targetReviewer);

            VerificationBulkItemResult itemResult = VerificationBulkItemResult.builder()
                    .bulkOperation(bulkOp)
                    .caseId(result.getCaseId())
                    .caseNumber(result.getCaseNumber())
                    .companyName(result.getCompanyName())
                    .status(result.getStatus())
                    .message(result.getMessage())
                    .retryEligible(result.isRetryEligible())
                    .createdAt(LocalDateTime.now())
                    .build();

            itemResults.add(itemResult);

            if (result.getStatus() == VerificationBulkItemStatus.SUCCESS) {
                successful++;
            } else if (result.getStatus() == VerificationBulkItemStatus.FAILED) {
                failed++;
            } else {
                skipped++;
            }
        }

        bulkItemResultRepository.saveAllAndFlush(itemResults);

        bulkOp.setProcessedItems(distinctCaseIds.size());
        bulkOp.setSuccessfulItems(successful);
        bulkOp.setFailedItems(failed);
        bulkOp.setSkippedItems(skipped);
        bulkOp.setCompletedAt(LocalDateTime.now());

        if (failed == 0 && skipped == 0) {
            bulkOp.setStatus(VerificationBulkOperationStatus.COMPLETED);
        } else if (successful > 0) {
            bulkOp.setStatus(VerificationBulkOperationStatus.PARTIALLY_COMPLETED);
        } else {
            bulkOp.setStatus(VerificationBulkOperationStatus.FAILED);
        }

        if (bulkOp.getItemResults() != null) {
            bulkOp.getItemResults().clear();
            bulkOp.getItemResults().addAll(itemResults);
        }

        VerificationBulkOperation saved = bulkOperationRepository.save(bulkOp);
        if (saved != null) {
            bulkOp = saved;
        }

        log.info("Bulk operation {} ({}) finished: {} success, {} failed, {} skipped",
                bulkOp.getOperationId(), bulkOp.getAction(), successful, failed, skipped);

        return mapToResponse(bulkOp, true);
    }

    @Override
    @Transactional(readOnly = true)
    public BulkOperationResponse getBulkOperation(String operationId, String adminEmail) {
        getAdminOrThrow(adminEmail);
        VerificationBulkOperation op = bulkOperationRepository.findByOperationId(operationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bulk operation not found: " + operationId));

        return mapToResponse(op, true);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BulkItemResultDto> getBulkOperationResults(
            String operationId, VerificationBulkItemStatus statusFilter, Pageable pageable, String adminEmail) {
        getAdminOrThrow(adminEmail);
        VerificationBulkOperation op = bulkOperationRepository.findByOperationId(operationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bulk operation not found: " + operationId));

        Page<VerificationBulkItemResult> page;
        if (statusFilter != null) {
            page = bulkItemResultRepository.findByBulkOperationIdAndStatus(op.getId(), statusFilter, pageable);
        } else {
            page = bulkItemResultRepository.findByBulkOperationId(op.getId(), pageable);
        }

        return PageResponse.of(page, item -> BulkItemResultDto.builder()
                .caseId(item.getCaseId())
                .caseNumber(item.getCaseNumber())
                .companyName(item.getCompanyName())
                .status(item.getStatus())
                .message(item.getMessage())
                .retryEligible(item.isRetryEligible())
                .build());
    }

    @Override
    @Transactional
    public BulkOperationResponse retryFailedItems(String operationId, String adminEmail) {
        User admin = getAdminOrThrow(adminEmail);
        VerificationBulkOperation op = bulkOperationRepository.findByOperationId(operationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bulk operation not found: " + operationId));

        List<VerificationBulkItemResult> retryEligibleItems = bulkItemResultRepository
                .findByBulkOperationIdAndRetryEligibleTrue(op.getId());

        if (retryEligibleItems.isEmpty()) {
            throw new BadRequestException("No eligible failed items to retry for operation: " + operationId);
        }

        BulkActionRequest originalRequest = deserializeParams(op.getActionParamsJson(), op.getAction());
        User targetReviewer = null;
        if (originalRequest.getTargetReviewerUserId() != null) {
            targetReviewer = userRepository.findById(originalRequest.getTargetReviewerUserId()).orElse(null);
        }

        for (VerificationBulkItemResult item : retryEligibleItems) {
            ItemExecutionResult result = itemExecutor.processSingleCase(item.getCaseId(), originalRequest, admin, targetReviewer);
            item.setStatus(result.getStatus());
            item.setMessage("[Retry] " + result.getMessage());
            item.setRetryEligible(result.isRetryEligible());
            bulkItemResultRepository.save(item);
        }

        // Recompute counts
        List<VerificationBulkItemResult> allItems = bulkItemResultRepository.findByBulkOperationId(op.getId());
        int successful = 0;
        int failed = 0;
        int skipped = 0;
        for (VerificationBulkItemResult item : allItems) {
            if (item.getStatus() == VerificationBulkItemStatus.SUCCESS) successful++;
            else if (item.getStatus() == VerificationBulkItemStatus.FAILED) failed++;
            else skipped++;
        }

        op.setSuccessfulItems(successful);
        op.setFailedItems(failed);
        op.setSkippedItems(skipped);
        if (failed == 0 && skipped == 0) {
            op.setStatus(VerificationBulkOperationStatus.COMPLETED);
        } else if (successful > 0) {
            op.setStatus(VerificationBulkOperationStatus.PARTIALLY_COMPLETED);
        } else {
            op.setStatus(VerificationBulkOperationStatus.FAILED);
        }
        bulkOperationRepository.save(op);

        return mapToResponse(op, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewerSummaryDto> getEligibleReviewers(String adminEmail) {
        getAdminOrThrow(adminEmail);
        List<User> reviewers = userRepository.findAll().stream()
                .filter(u -> u.getRole() == Role.ADMIN || u.getRole() == Role.SUPER_ADMIN || u.getRole() == Role.MODERATOR)
                .toList();

        List<CompanyVerificationCase> allCases = caseRepository.findAll();

        return reviewers.stream().map(reviewer -> {
            long activeCases = allCases.stream()
                    .filter(c -> c.getAssignedReviewer() != null &&
                            c.getAssignedReviewer().getId().equals(reviewer.getId()) &&
                            c.getStatus() != VerificationCaseStatus.APPROVED &&
                            c.getStatus() != VerificationCaseStatus.REJECTED &&
                            c.getStatus() != VerificationCaseStatus.CANCELLED)
                    .count();

            return ReviewerSummaryDto.builder()
                    .id(reviewer.getId())
                    .name(reviewer.getName() != null ? reviewer.getName() : reviewer.getEmail())
                    .email(reviewer.getEmail())
                    .role(reviewer.getRole().name())
                    .activeCasesCount(activeCases)
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCases(BulkExportRequest request, String adminEmail) {
        getAdminOrThrow(adminEmail);
        List<CompanyVerificationCase> cases;

        if (request != null && request.getCaseIds() != null && !request.getCaseIds().isEmpty()) {
            cases = caseRepository.findAllById(request.getCaseIds());
        } else if (request != null && request.getStatusFilter() != null) {
            cases = caseRepository.findAll().stream()
                    .filter(c -> c.getStatus() == request.getStatusFilter())
                    .toList();
        } else {
            cases = caseRepository.findAll();
        }

        StringBuilder csv = new StringBuilder();
        csv.append("Case Number,Company Name,Legal Name,Domain,Country,Status,Current Stage,Priority,Submitted At,Assigned Reviewer\n");

        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        for (CompanyVerificationCase c : cases) {
            String caseNum = escapeCsv(c.getCaseNumber());
            String compName = escapeCsv(c.getCompany() != null ? c.getCompany().getName() : "");
            String legalName = escapeCsv(c.getCompany() != null ? c.getCompany().getLegalRegisteredName() : "");
            String domain = escapeCsv(c.getCompany() != null ? c.getCompany().getDomain() : "");
            String country = escapeCsv(c.getCompany() != null ? c.getCompany().getCountry() : "");
            String status = c.getStatus() != null ? c.getStatus().name() : "";
            String currentStage = c.getCurrentStage() != null ? c.getCurrentStage().name() : "";
            String priority = c.getPriority() != null ? c.getPriority() : "MEDIUM";
            String submittedAt = c.getSubmittedAt() != null ? c.getSubmittedAt().format(dtf) : "";
            String reviewer = escapeCsv(c.getAssignedReviewer() != null ? c.getAssignedReviewer().getEmail() : "Unassigned");

            csv.append(String.format("%s,%s,%s,%s,%s,%s,%s,%s,%s,%s\n",
                    caseNum, compName, legalName, domain, country, status, currentStage, priority, submittedAt, reviewer));
        }

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void validateBulkActionRequest(BulkActionRequest request) {
        if (request == null) {
            throw new BadRequestException("Bulk action request cannot be null");
        }
        if (request.getAction() == null) {
            throw new BadRequestException("Action type is required");
        }
        if (request.getCaseIds() == null || request.getCaseIds().isEmpty()) {
            throw new BadRequestException("At least one verification case ID must be provided");
        }
        if (request.getCaseIds().size() > MAX_BATCH_SIZE) {
            throw new BadRequestException("Batch size exceeds maximum limit of " + MAX_BATCH_SIZE + " items");
        }
        if (request.getAction() == VerificationBulkActionType.REJECT) {
            if (request.getReason() == null || request.getReason().trim().isBlank()) {
                throw new BadRequestException("Rejection reason is mandatory for bulk rejection");
            }
        }
        if (request.getAction() == VerificationBulkActionType.REQUEST_CORRECTIONS) {
            if (request.getReason() == null || request.getReason().trim().isBlank()) {
                throw new BadRequestException("Correction details and reason are mandatory for correction requests");
            }
        }
    }

    private User getAdminOrThrow(String email) {
        if (email == null || email.isBlank()) {
            throw new BadRequestException("Authentication required");
        }
        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));

        if (user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
            throw new org.springframework.security.access.AccessDeniedException("Access denied: verification bulk actions require administrative privileges");
        }
        return user;
    }

    private String serializeParams(BulkActionRequest request) {
        try {
            Map<String, Object> map = new HashMap<>();
            map.put("targetReviewerUserId", request.getTargetReviewerUserId());
            map.put("reason", request.getReason());
            map.put("notes", request.getNotes());
            map.put("category", request.getCategory());
            map.put("requestedFields", request.getRequestedFields());
            if (request.getStageType() != null) {
                map.put("stageType", request.getStageType().name());
            }
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    private BulkActionRequest deserializeParams(String json, VerificationBulkActionType action) {
        try {
            if (json == null || json.isBlank()) {
                return BulkActionRequest.builder().action(action).build();
            }
            Map<String, Object> map = objectMapper.readValue(json, Map.class);
            BulkActionRequest req = BulkActionRequest.builder().action(action).build();
            if (map.get("targetReviewerUserId") != null) {
                req.setTargetReviewerUserId(((Number) map.get("targetReviewerUserId")).longValue());
            }
            if (map.get("reason") != null) {
                req.setReason((String) map.get("reason"));
            }
            if (map.get("notes") != null) {
                req.setNotes((String) map.get("notes"));
            }
            if (map.get("category") != null) {
                req.setCategory((String) map.get("category"));
            }
            if (map.get("stageType") != null) {
                req.setStageType(VerificationStageType.valueOf((String) map.get("stageType")));
            }
            return req;
        } catch (Exception e) {
            return BulkActionRequest.builder().action(action).build();
        }
    }

    private BulkOperationResponse mapToResponse(VerificationBulkOperation op, boolean includeResults) {
        List<BulkItemResultDto> itemDtos = null;
        if (includeResults) {
            List<VerificationBulkItemResult> items = op.getItemResults();
            if (items == null || items.isEmpty()) {
                items = bulkItemResultRepository.findByBulkOperationId(op.getId());
            }
            if (items != null) {
                itemDtos = items.stream().map(item -> BulkItemResultDto.builder()
                        .caseId(item.getCaseId())
                        .caseNumber(item.getCaseNumber())
                        .companyName(item.getCompanyName())
                        .status(item.getStatus())
                        .message(item.getMessage())
                        .retryEligible(item.isRetryEligible())
                        .build()).collect(Collectors.toList());
            }
        }

        return BulkOperationResponse.builder()
                .operationId(op.getOperationId())
                .action(op.getAction())
                .status(op.getStatus())
                .totalItems(op.getTotalItems())
                .processedItems(op.getProcessedItems())
                .successfulItems(op.getSuccessfulItems())
                .failedItems(op.getFailedItems())
                .skippedItems(op.getSkippedItems())
                .initiatedByEmail(op.getInitiatedByEmail())
                .createdAt(op.getCreatedAt())
                .completedAt(op.getCompletedAt())
                .errorMessage(op.getErrorMessage())
                .results(itemDtos)
                .build();
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}

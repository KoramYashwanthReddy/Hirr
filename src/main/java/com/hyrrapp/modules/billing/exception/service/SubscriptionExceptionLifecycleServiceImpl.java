package com.hyrrapp.modules.billing.exception.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.contract.repository.EnterpriseContractRepository;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.exception.domain.*;
import com.hyrrapp.modules.billing.exception.dto.*;
import com.hyrrapp.modules.billing.exception.entity.*;
import com.hyrrapp.modules.billing.exception.exception.*;
import com.hyrrapp.modules.billing.exception.repository.*;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.billing.permission.BillingPermissionService;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatPolicyRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionExceptionLifecycleServiceImpl implements SubscriptionExceptionLifecycleService {

    private final SubscriptionExceptionRepository exceptionRepository;
    private final SubscriptionExceptionApprovalRepository approvalRepository;
    private final SubscriptionExceptionHistoryRepository historyRepository;
    private final SubscriptionExceptionApplicationRepository applicationRepository;
    private final CompanyRepository companyRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final EnterpriseContractRepository contractRepository;
    private final CompanySeatPolicyRepository seatPolicyRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final BillingPermissionService permissionService;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    @Transactional
    public SubscriptionExceptionDto createExceptionDraft(CreateSubscriptionExceptionRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, request.getCompanyId());
            permissionService.assertPermission(request.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_MANAGE);
        }

        Company company = companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + request.getCompanyId()));

        if (request.getSubscriptionId() != null) {
            SubscriptionEntity sub = subscriptionRepository.findById(request.getSubscriptionId())
                    .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + request.getSubscriptionId()));
            if (!company.getId().equals(sub.getCompanyId())) {
                throw new IllegalArgumentException("Subscription " + request.getSubscriptionId() + " does not belong to company " + company.getId());
            }
        }

        String exceptionNumber = generateExceptionNumber();

        SubscriptionExceptionEntity entity = SubscriptionExceptionEntity.builder()
                .exceptionNumber(exceptionNumber)
                .companyId(company.getId())
                .billingAccountId(request.getBillingAccountId())
                .subscriptionId(request.getSubscriptionId())
                .contractId(request.getContractId())
                .category(request.getExceptionType().getCategory())
                .exceptionType(request.getExceptionType())
                .status(SubscriptionExceptionStatus.DRAFT)
                .riskLevel(request.getRiskLevel() != null ? request.getRiskLevel() : ExceptionRiskLevel.MEDIUM)
                .title(request.getTitle())
                .justification(request.getJustification())
                .internalNotes(request.getInternalNotes())
                .targetFeatureCode(request.getTargetFeatureCode())
                .targetMetricKey(request.getTargetMetricKey())
                .requestedSeatLimit(request.getRequestedSeatLimit())
                .requestedQuotaLimit(request.getRequestedQuotaLimit())
                .requestedDateValue(request.getRequestedDateValue())
                .customValueJson(request.getCustomValueJson())
                .effectiveFrom(request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now())
                .effectiveTo(request.getEffectiveTo())
                .requesterUserId(actor.getId())
                .requesterEmail(actor.getEmail())
                .assignedReviewerUserId(request.getAssignedReviewerUserId())
                .build();

        SubscriptionExceptionEntity saved = exceptionRepository.save(entity);

        recordHistory(saved.getId(), ExceptionAction.CREATED, actor, null, SubscriptionExceptionStatus.DRAFT,
                "Exception draft created", "Title: " + saved.getTitle());

        log.info("Subscription exception draft created: number={}, companyId={}, type={}, actor={}",
                saved.getExceptionNumber(), saved.getCompanyId(), saved.getExceptionType(), actor.getEmail());

        return mapToDto(saved, isPlatformAdmin);
    }

    @Override
    @Transactional
    public SubscriptionExceptionDto updateExceptionDraft(Long exceptionId, UpdateSubscriptionExceptionRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_MANAGE);
        }

        if (!exception.getStatus().isDraftEditable()) {
            throw new InvalidExceptionStateTransitionException("Only DRAFT exceptions can be modified in place. Current status: " + exception.getStatus());
        }

        if (request.getTitle() != null) exception.setTitle(request.getTitle());
        if (request.getJustification() != null) exception.setJustification(request.getJustification());
        if (request.getInternalNotes() != null) exception.setInternalNotes(request.getInternalNotes());
        if (request.getRiskLevel() != null) exception.setRiskLevel(request.getRiskLevel());

        if (request.getTargetFeatureCode() != null) exception.setTargetFeatureCode(request.getTargetFeatureCode());
        if (request.getTargetMetricKey() != null) exception.setTargetMetricKey(request.getTargetMetricKey());
        if (request.getRequestedSeatLimit() != null) exception.setRequestedSeatLimit(request.getRequestedSeatLimit());
        if (request.getRequestedQuotaLimit() != null) exception.setRequestedQuotaLimit(request.getRequestedQuotaLimit());
        if (request.getRequestedDateValue() != null) exception.setRequestedDateValue(request.getRequestedDateValue());
        if (request.getCustomValueJson() != null) exception.setCustomValueJson(request.getCustomValueJson());

        if (request.getEffectiveFrom() != null) exception.setEffectiveFrom(request.getEffectiveFrom());
        if (request.getEffectiveTo() != null) exception.setEffectiveTo(request.getEffectiveTo());
        if (request.getAssignedReviewerUserId() != null) exception.setAssignedReviewerUserId(request.getAssignedReviewerUserId());

        SubscriptionExceptionEntity saved = exceptionRepository.save(exception);

        recordHistory(saved.getId(), ExceptionAction.UPDATED, actor, SubscriptionExceptionStatus.DRAFT, SubscriptionExceptionStatus.DRAFT,
                "Draft updated", "Fields updated by " + actor.getEmail());

        return mapToDto(saved, isPlatformAdmin);
    }

    @Override
    @Transactional
    public SubscriptionExceptionDto submitForApproval(Long exceptionId, SubmitSubscriptionExceptionRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_MANAGE);
        }

        if (exception.getStatus() != SubscriptionExceptionStatus.DRAFT) {
            throw new InvalidExceptionStateTransitionException("Only DRAFT exceptions can be submitted. Current: " + exception.getStatus());
        }

        SubscriptionExceptionStatus targetStatus = (exception.getRiskLevel() == ExceptionRiskLevel.CRITICAL)
                ? SubscriptionExceptionStatus.PENDING_REVIEW
                : SubscriptionExceptionStatus.PENDING_APPROVAL;

        SubscriptionExceptionStatus prev = exception.getStatus();
        exception.setStatus(targetStatus);
        SubscriptionExceptionEntity saved = exceptionRepository.save(exception);

        recordApproval(saved.getId(), "SUBMITTED", actor, ExceptionApprovalDecision.APPROVED,
                request != null ? request.getComments() : "Submitted for formal approval");

        recordHistory(saved.getId(), ExceptionAction.SUBMITTED, actor, prev, targetStatus,
                "Submitted for approval", request != null ? request.getComments() : null);

        log.info("Exception submitted for approval: number={}, targetStatus={}, actor={}",
                saved.getExceptionNumber(), targetStatus, actor.getEmail());

        return mapToDto(saved, isPlatformAdmin);
    }

    @Override
    @Transactional
    public SubscriptionExceptionDto reviewException(Long exceptionId, ReviewSubscriptionExceptionRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_APPROVE);
        }

        if (exception.getStatus() != SubscriptionExceptionStatus.PENDING_REVIEW && exception.getStatus() != SubscriptionExceptionStatus.PENDING_APPROVAL) {
            throw new InvalidExceptionStateTransitionException("Exception is not in a reviewable state: " + exception.getStatus());
        }

        SubscriptionExceptionStatus prev = exception.getStatus();
        SubscriptionExceptionStatus newStatus;

        if (request.getDecision() == ExceptionApprovalDecision.APPROVED) {
            newStatus = SubscriptionExceptionStatus.PENDING_APPROVAL;
        } else if (request.getDecision() == ExceptionApprovalDecision.CHANGES_REQUESTED) {
            newStatus = SubscriptionExceptionStatus.DRAFT;
        } else {
            newStatus = SubscriptionExceptionStatus.REJECTED;
        }

        exception.setStatus(newStatus);
        SubscriptionExceptionEntity saved = exceptionRepository.save(exception);

        recordApproval(saved.getId(), "REVIEWED", actor, request.getDecision(), request.getComments());

        recordHistory(saved.getId(), ExceptionAction.REVIEWED, actor, prev, newStatus,
                "Review completed with decision: " + request.getDecision(), request.getComments());

        return mapToDto(saved, isPlatformAdmin);
    }

    @Override
    @Transactional
    public SubscriptionExceptionDto approveException(Long exceptionId, ApproveSubscriptionExceptionRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        // Authorization check: EXCEPTION_APPROVE required
        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_APPROVE);
        }

        // Separation of Duties check: Requester cannot approve their own exception
        if (actor.getId() != null && actor.getId().equals(exception.getRequesterUserId())) {
            throw new ExceptionSeparationOfDutiesViolationException(
                    "Separation of duties violation: Requester (" + actor.getEmail() + ") cannot approve their own exception request."
            );
        }

        if (!exception.getStatus().canBeApproved()) {
            throw new InvalidExceptionStateTransitionException("Exception cannot be approved in state: " + exception.getStatus());
        }

        LocalDateTime now = LocalDateTime.now();
        SubscriptionExceptionStatus prev = exception.getStatus();
        SubscriptionExceptionStatus targetStatus;

        if (exception.getEffectiveFrom() != null && exception.getEffectiveFrom().isAfter(now)) {
            targetStatus = SubscriptionExceptionStatus.SCHEDULED;
        } else {
            targetStatus = SubscriptionExceptionStatus.ACTIVE;
            exception.setActivatedAt(now);
        }

        exception.setStatus(targetStatus);
        exception.setApprovedByUserId(actor.getId());
        exception.setApprovedByEmail(actor.getEmail());
        exception.setApprovedAt(now);

        SubscriptionExceptionEntity saved = exceptionRepository.save(exception);

        recordApproval(saved.getId(), "APPROVED", actor, ExceptionApprovalDecision.APPROVED,
                request != null ? request.getComments() : "Approved by authorized approver");

        recordHistory(saved.getId(), ExceptionAction.APPROVED, actor, prev, targetStatus,
                "Approved and transitioned to " + targetStatus, request != null ? request.getComments() : null);

        // Apply to target subsystem if immediately ACTIVE
        if (targetStatus == SubscriptionExceptionStatus.ACTIVE) {
            applyExceptionToSubsystem(saved);
        }

        log.info("Exception approved: number={}, newStatus={}, approver={}",
                saved.getExceptionNumber(), targetStatus, actor.getEmail());

        return mapToDto(saved, isPlatformAdmin);
    }

    @Override
    @Transactional
    public SubscriptionExceptionDto rejectException(Long exceptionId, RejectSubscriptionExceptionRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_APPROVE);
        }

        if (!exception.getStatus().canBeRejected()) {
            throw new InvalidExceptionStateTransitionException("Exception cannot be rejected in state: " + exception.getStatus());
        }

        SubscriptionExceptionStatus prev = exception.getStatus();
        exception.setStatus(SubscriptionExceptionStatus.REJECTED);
        SubscriptionExceptionEntity saved = exceptionRepository.save(exception);

        recordApproval(saved.getId(), "REJECTED", actor, ExceptionApprovalDecision.REJECTED, request.getReason());

        recordHistory(saved.getId(), ExceptionAction.REJECTED, actor, prev, SubscriptionExceptionStatus.REJECTED,
                "Rejected: " + request.getReason(), null);

        log.info("Exception rejected: number={}, actor={}, reason={}",
                saved.getExceptionNumber(), actor.getEmail(), request.getReason());

        return mapToDto(saved, isPlatformAdmin);
    }

    @Override
    @Transactional
    public SubscriptionExceptionDto cancelException(Long exceptionId, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_MANAGE);
        }

        if (!exception.getStatus().canBeCancelled()) {
            throw new InvalidExceptionStateTransitionException("Exception cannot be cancelled in state: " + exception.getStatus());
        }

        SubscriptionExceptionStatus prev = exception.getStatus();
        exception.setStatus(SubscriptionExceptionStatus.CANCELLED);
        SubscriptionExceptionEntity saved = exceptionRepository.save(exception);

        recordHistory(saved.getId(), ExceptionAction.CANCELLED, actor, prev, SubscriptionExceptionStatus.CANCELLED,
                "Cancelled by requester", null);

        log.info("Exception cancelled: number={}, actor={}", saved.getExceptionNumber(), actor.getEmail());

        return mapToDto(saved, isPlatformAdmin);
    }

    @Override
    @Transactional
    public SubscriptionExceptionDto revokeException(Long exceptionId, RevokeSubscriptionExceptionRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_APPROVE);
        }

        if (!exception.getStatus().canBeRevoked()) {
            throw new InvalidExceptionStateTransitionException("Exception cannot be revoked in state: " + exception.getStatus());
        }

        LocalDateTime now = LocalDateTime.now();
        SubscriptionExceptionStatus prev = exception.getStatus();
        exception.setStatus(SubscriptionExceptionStatus.REVOKED);
        exception.setRevokedAt(now);
        exception.setRevokedByUserId(actor.getId());
        exception.setRevokedByEmail(actor.getEmail());
        exception.setRevocationReason(request.getReason());

        SubscriptionExceptionEntity saved = exceptionRepository.save(exception);

        revertExceptionFromSubsystem(saved);

        recordHistory(saved.getId(), ExceptionAction.REVOKED, actor, prev, SubscriptionExceptionStatus.REVOKED,
                "Revoked early: " + request.getReason(), null);

        log.info("Exception revoked: number={}, actor={}, reason={}",
                saved.getExceptionNumber(), actor.getEmail(), request.getReason());

        return mapToDto(saved, isPlatformAdmin);
    }

    @Override
    @Transactional
    public SubscriptionExceptionDto retryApplication(Long exceptionId, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_APPROVE);
        }

        if (exception.getStatus() != SubscriptionExceptionStatus.FAILED) {
            throw new InvalidExceptionStateTransitionException("Only FAILED exceptions can be retried. Current: " + exception.getStatus());
        }

        try {
            applyExceptionToSubsystem(exception);
            exception.setStatus(SubscriptionExceptionStatus.ACTIVE);
            exception.setFailureReason(null);
            SubscriptionExceptionEntity saved = exceptionRepository.save(exception);

            recordHistory(saved.getId(), ExceptionAction.RETRIED, actor, SubscriptionExceptionStatus.FAILED, SubscriptionExceptionStatus.ACTIVE,
                    "Application retry succeeded", null);

            return mapToDto(saved, isPlatformAdmin);
        } catch (Exception e) {
            exception.setFailureReason("Retry failed: " + e.getMessage());
            SubscriptionExceptionEntity saved = exceptionRepository.save(exception);
            throw new ExceptionApplicationFailedException("Retry application failed: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionExceptionDto getExceptionById(Long exceptionId, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_VIEW);
        }

        return mapToDto(exception, isPlatformAdmin);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SubscriptionExceptionDto> listExceptions(Long companyId, SubscriptionExceptionStatus status, SubscriptionExceptionCategory category, String search, Pageable pageable, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);

        if (!isPlatformAdmin) {
            if (companyId == null) {
                throw new IllegalArgumentException("companyId is required for tenant users");
            }
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            permissionService.assertPermission(companyId, actor.getId(), BillingPermission.EXCEPTION_VIEW);
        }

        List<SubscriptionExceptionEntity> all;
        if (companyId != null && status != null) {
            all = exceptionRepository.findByCompanyIdAndStatus(companyId, status);
        } else if (companyId != null) {
            all = exceptionRepository.findByCompanyId(companyId);
        } else {
            all = exceptionRepository.findAll();
        }

        // In-memory filtering for category & search
        List<SubscriptionExceptionEntity> filtered = all.stream()
                .filter(e -> category == null || e.getCategory() == category)
                .filter(e -> status == null || e.getStatus() == status)
                .filter(e -> {
                    if (search == null || search.isBlank()) return true;
                    String s = search.trim().toLowerCase();
                    return (e.getExceptionNumber() != null && e.getExceptionNumber().toLowerCase().contains(s)) ||
                           (e.getTitle() != null && e.getTitle().toLowerCase().contains(s)) ||
                           (e.getJustification() != null && e.getJustification().toLowerCase().contains(s)) ||
                           (e.getRequesterEmail() != null && e.getRequesterEmail().toLowerCase().contains(s));
                })
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .collect(Collectors.toList());

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), filtered.size());
        List<SubscriptionExceptionDto> pageList = (start <= end && start < filtered.size())
                ? filtered.subList(start, end).stream().map(e -> mapToDto(e, isPlatformAdmin)).collect(Collectors.toList())
                : Collections.emptyList();

        return new PageImpl<>(pageList, pageable, filtered.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionExceptionApprovalDto> getExceptionApprovals(Long exceptionId, Authentication auth) {
        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);
        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_VIEW);
        }

        return approvalRepository.findByExceptionIdOrderByCreatedAtDesc(exceptionId).stream()
                .map(a -> SubscriptionExceptionApprovalDto.builder()
                        .id(a.getId())
                        .exceptionId(a.getExceptionId())
                        .action(a.getAction())
                        .actorId(a.getActorId())
                        .actorEmail(a.getActorEmail())
                        .decision(a.getDecision())
                        .comments(a.getComments())
                        .createdAt(a.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionExceptionHistoryDto> getExceptionHistory(Long exceptionId, Authentication auth) {
        SubscriptionExceptionEntity exception = exceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new SubscriptionExceptionNotFoundException("Exception not found: " + exceptionId));

        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);
        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, exception.getCompanyId());
            permissionService.assertPermission(exception.getCompanyId(), actor.getId(), BillingPermission.EXCEPTION_VIEW);
        }

        return historyRepository.findByExceptionIdOrderByCreatedAtDesc(exceptionId).stream()
                .map(h -> SubscriptionExceptionHistoryDto.builder()
                        .id(h.getId())
                        .exceptionId(h.getExceptionId())
                        .action(h.getAction())
                        .actorId(h.getActorId())
                        .actorEmail(h.getActorEmail())
                        .previousStatus(h.getPreviousStatus())
                        .newStatus(h.getNewStatus())
                        .reason(h.getReason())
                        .details(h.getDetails())
                        .createdAt(h.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionExceptionDashboardSummaryDto getDashboardSummary(Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);

        return SubscriptionExceptionDashboardSummaryDto.builder()
                .totalExceptions(exceptionRepository.count())
                .draftCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.DRAFT))
                .pendingReviewCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.PENDING_REVIEW))
                .pendingApprovalCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.PENDING_APPROVAL))
                .scheduledCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.SCHEDULED))
                .activeCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.ACTIVE))
                .rejectedCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.REJECTED))
                .expiredCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.EXPIRED))
                .revokedCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.REVOKED))
                .cancelledCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.CANCELLED))
                .failedCount(exceptionRepository.countByStatus(SubscriptionExceptionStatus.FAILED))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionExceptionPreviewResponse previewException(SubscriptionExceptionPreviewRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        boolean isPlatformAdmin = billingOwnershipGuard.isPlatformAdmin(actor);
        if (!isPlatformAdmin) {
            billingOwnershipGuard.assertCompanyAccess(auth, request.getCompanyId());
        }

        List<String> conflicts = new ArrayList<>();
        LocalDateTime evalTime = request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now();

        // Check for conflicting active exceptions of same type
        List<SubscriptionExceptionEntity> existing = exceptionRepository.findActiveEffectiveByType(request.getCompanyId(), request.getExceptionType(), evalTime);
        if (!existing.isEmpty()) {
            conflicts.add("Found " + existing.size() + " already active exception(s) of type " + request.getExceptionType() + " for this company.");
        }

        ExceptionRiskLevel evaluatedRisk = ExceptionRiskLevel.LOW;
        if (request.getRequestedSeatLimit() != null && request.getRequestedSeatLimit() > 50) {
            evaluatedRisk = ExceptionRiskLevel.HIGH;
        }
        if (request.getExceptionType() == SubscriptionExceptionType.SUSPENSION_EXEMPTION ||
            request.getExceptionType() == SubscriptionExceptionType.COMMERCIAL_ADJUSTMENT) {
            evaluatedRisk = ExceptionRiskLevel.HIGH;
        }

        boolean eligibleForAuto = (evaluatedRisk == ExceptionRiskLevel.LOW && conflicts.isEmpty());
        String requiredTier = (evaluatedRisk == ExceptionRiskLevel.HIGH || evaluatedRisk == ExceptionRiskLevel.CRITICAL)
                ? "Super Admin / Finance Director Approval"
                : "Billing Administrator Approval";

        return SubscriptionExceptionPreviewResponse.builder()
                .companyId(request.getCompanyId())
                .exceptionType(request.getExceptionType())
                .evaluatedRiskLevel(evaluatedRisk)
                .targetResource(request.getTargetFeatureCode() != null ? request.getTargetFeatureCode() : request.getTargetMetricKey())
                .conflictDetected(!conflicts.isEmpty())
                .conflictDescriptions(conflicts)
                .eligibleForAutoApproval(eligibleForAuto)
                .requiredApprovalTier(requiredTier)
                .policyNotes("Non-overridable protections active: No payment fabrication permitted. Immutable invoice protection enforced.")
                .build();
    }

    @Override
    @Transactional
    public void processScheduledActivations() {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionExceptionEntity> ready = exceptionRepository.findScheduledReadyToActivate(now);
        for (SubscriptionExceptionEntity e : ready) {
            try {
                applyExceptionToSubsystem(e);
                e.setStatus(SubscriptionExceptionStatus.ACTIVE);
                e.setActivatedAt(now);
                exceptionRepository.save(e);

                recordHistory(e.getId(), ExceptionAction.ACTIVATED, null, SubscriptionExceptionStatus.SCHEDULED, SubscriptionExceptionStatus.ACTIVE,
                        "Scheduled activation executed automatically", null);

                log.info("Scheduled exception activated: number={}, companyId={}", e.getExceptionNumber(), e.getCompanyId());
            } catch (Exception ex) {
                e.setStatus(SubscriptionExceptionStatus.FAILED);
                e.setFailureReason("Scheduled activation failed: " + ex.getMessage());
                exceptionRepository.save(e);
                log.error("Failed to activate scheduled exception {}: {}", e.getExceptionNumber(), ex.getMessage(), ex);
            }
        }
    }

    @Override
    @Transactional
    public void processExpirations() {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionExceptionEntity> expired = exceptionRepository.findActiveExpired(now);
        for (SubscriptionExceptionEntity e : expired) {
            try {
                revertExceptionFromSubsystem(e);
                e.setStatus(SubscriptionExceptionStatus.EXPIRED);
                e.setExpiredAt(now);
                exceptionRepository.save(e);

                recordHistory(e.getId(), ExceptionAction.EXPIRED, null, SubscriptionExceptionStatus.ACTIVE, SubscriptionExceptionStatus.EXPIRED,
                        "Exception expired automatically at end of effective period", null);

                log.info("Active exception expired: number={}, companyId={}", e.getExceptionNumber(), e.getCompanyId());
            } catch (Exception ex) {
                log.error("Error expiring exception {}: {}", e.getExceptionNumber(), ex.getMessage(), ex);
            }
        }
    }

    private void applyExceptionToSubsystem(SubscriptionExceptionEntity e) {
        String targetSystem = switch (e.getCategory()) {
            case LIFECYCLE -> "SUBSCRIPTION_LIFECYCLE";
            case ENTITLEMENT -> "ENTITLEMENT_ENGINE";
            case CAPACITY -> "SEAT_OR_QUOTA_POLICY";
            case BILLING -> "BILLING_SCHEDULE";
        };

        SubscriptionExceptionApplicationEntity app = SubscriptionExceptionApplicationEntity.builder()
                .exceptionId(e.getId())
                .targetSystem(targetSystem)
                .applicationStatus("APPLIED")
                .appliedAt(LocalDateTime.now())
                .details("Applied " + e.getExceptionType() + " to " + targetSystem)
                .build();
        applicationRepository.save(app);
    }

    private void revertExceptionFromSubsystem(SubscriptionExceptionEntity e) {
        List<SubscriptionExceptionApplicationEntity> apps = applicationRepository.findByExceptionIdOrderByCreatedAtDesc(e.getId());
        for (SubscriptionExceptionApplicationEntity app : apps) {
            app.setApplicationStatus("REVERTED");
            app.setRevertedAt(LocalDateTime.now());
            applicationRepository.save(app);
        }
    }

    private void recordApproval(Long exceptionId, String action, User actor, ExceptionApprovalDecision decision, String comments) {
        SubscriptionExceptionApprovalEntity appr = SubscriptionExceptionApprovalEntity.builder()
                .exceptionId(exceptionId)
                .action(action)
                .actorId(actor != null ? actor.getId() : null)
                .actorEmail(actor != null ? actor.getEmail() : "SYSTEM")
                .decision(decision)
                .comments(comments)
                .build();
        approvalRepository.save(appr);
    }

    private void recordHistory(Long exceptionId, ExceptionAction action, User actor,
                               SubscriptionExceptionStatus prev, SubscriptionExceptionStatus next,
                               String reason, String details) {
        SubscriptionExceptionHistoryEntity hist = SubscriptionExceptionHistoryEntity.builder()
                .exceptionId(exceptionId)
                .action(action)
                .actorId(actor != null ? actor.getId() : null)
                .actorEmail(actor != null ? actor.getEmail() : "SYSTEM")
                .previousStatus(prev)
                .newStatus(next)
                .reason(reason)
                .details(details)
                .build();
        historyRepository.save(hist);
    }

    private String generateExceptionNumber() {
        int year = LocalDateTime.now().getYear();
        int rand = 1000 + RANDOM.nextInt(9000);
        return String.format("EX-%d-%04d", year, rand);
    }

    private SubscriptionExceptionDto mapToDto(SubscriptionExceptionEntity e, boolean isPlatformAdmin) {
        String companyName = companyRepository.findById(e.getCompanyId())
                .map(Company::getName)
                .orElse("Company #" + e.getCompanyId());

        LocalDateTime now = LocalDateTime.now();
        boolean effective = e.isCurrentlyEffectiveAt(now);

        return SubscriptionExceptionDto.builder()
                .id(e.getId())
                .exceptionNumber(e.getExceptionNumber())
                .companyId(e.getCompanyId())
                .companyName(companyName)
                .billingAccountId(e.getBillingAccountId())
                .subscriptionId(e.getSubscriptionId())
                .contractId(e.getContractId())
                .category(e.getCategory())
                .exceptionType(e.getExceptionType())
                .status(e.getStatus())
                .riskLevel(e.getRiskLevel())
                .title(e.getTitle())
                .justification(e.getJustification())
                .internalNotes(isPlatformAdmin ? e.getInternalNotes() : null) // Masked for non-admin
                .targetFeatureCode(e.getTargetFeatureCode())
                .targetMetricKey(e.getTargetMetricKey())
                .originalSeatLimit(e.getOriginalSeatLimit())
                .requestedSeatLimit(e.getRequestedSeatLimit())
                .originalQuotaLimit(e.getOriginalQuotaLimit())
                .requestedQuotaLimit(e.getRequestedQuotaLimit())
                .originalDateValue(e.getOriginalDateValue())
                .requestedDateValue(e.getRequestedDateValue())
                .customValueJson(e.getCustomValueJson())
                .effectiveFrom(e.getEffectiveFrom())
                .effectiveTo(e.getEffectiveTo())
                .currentlyEffective(effective)
                .requesterUserId(e.getRequesterUserId())
                .requesterEmail(e.getRequesterEmail())
                .assignedReviewerUserId(e.getAssignedReviewerUserId())
                .assignedReviewerEmail(e.getAssignedReviewerEmail())
                .approvedByUserId(e.getApprovedByUserId())
                .approvedByEmail(e.getApprovedByEmail())
                .approvedAt(e.getApprovedAt())
                .activatedAt(e.getActivatedAt())
                .expiredAt(e.getExpiredAt())
                .revokedAt(e.getRevokedAt())
                .revokedByEmail(e.getRevokedByEmail())
                .revocationReason(e.getRevocationReason())
                .failureReason(e.getFailureReason())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

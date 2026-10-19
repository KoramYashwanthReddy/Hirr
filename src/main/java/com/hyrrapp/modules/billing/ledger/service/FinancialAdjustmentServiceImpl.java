package com.hyrrapp.modules.billing.ledger.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.domain.exception.InvalidFinancialAdjustmentException;
import com.hyrrapp.modules.billing.dto.ledger.FinancialAdjustmentApprovalDto;
import com.hyrrapp.modules.billing.dto.ledger.FinancialAdjustmentRequestDto;
import com.hyrrapp.modules.billing.dto.ledger.FinancialAdjustmentResponseDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.FinancialAdjustmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FinancialAdjustmentServiceImpl implements FinancialAdjustmentService {

    private final FinancialAdjustmentRepository adjustmentRepository;
    private final FinancialLedgerPostingService postingService;

    private static final DateTimeFormatter REF_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    @Override
    @Transactional
    public FinancialAdjustmentResponseDto requestAdjustment(FinancialAdjustmentRequestDto request, String actor) {
        Objects.requireNonNull(request, "request cannot be null");
        Objects.requireNonNull(request.getBillingAccountId(), "billingAccountId is required");
        Objects.requireNonNull(request.getAdjustmentType(), "adjustmentType is required");
        Objects.requireNonNull(request.getAmount(), "amount is required");

        BigDecimal sanitizedAmount = request.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (sanitizedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialAdjustmentException("Adjustment amount must be strictly positive");
        }

        String ref = "ADJ-" + LocalDateTime.now().format(REF_DATE_FORMAT) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String effectiveActor = (actor != null && !actor.isBlank()) ? actor.trim() : "SYSTEM";
        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank()) ? request.getCurrency().trim().toUpperCase() : "INR";

        FinancialAdjustmentEntity entity = FinancialAdjustmentEntity.builder()
                .adjustmentReference(ref)
                .billingAccountId(request.getBillingAccountId())
                .adjustmentType(request.getAdjustmentType())
                .amount(sanitizedAmount)
                .currency(currency)
                .status(FinancialAdjustmentStatus.PENDING_APPROVAL)
                .reason(request.getReason() != null ? request.getReason().trim() : "Administrative adjustment requested")
                .requestedBy(effectiveActor)
                .build();

        FinancialAdjustmentEntity saved = adjustmentRepository.save(entity);
        log.info("Financial adjustment requested {}: type={}, amount={} {}, account={}, by={}",
                saved.getAdjustmentReference(), saved.getAdjustmentType(), saved.getAmount(), saved.getCurrency(),
                saved.getBillingAccountId(), saved.getRequestedBy());

        return toDto(saved);
    }

    @Override
    @Transactional
    public FinancialAdjustmentResponseDto approveAdjustment(Long adjustmentId, FinancialAdjustmentApprovalDto approval, String actor) {
        FinancialAdjustmentEntity adjustment = adjustmentRepository.findById(adjustmentId)
                .orElseThrow(() -> new InvalidFinancialAdjustmentException("Adjustment not found with ID: " + adjustmentId));

        if (adjustment.getStatus() != FinancialAdjustmentStatus.PENDING_APPROVAL) {
            throw new InvalidFinancialAdjustmentException("Cannot approve adjustment in state: " + adjustment.getStatus());
        }

        String effectiveApprover = (actor != null && !actor.isBlank()) ? actor.trim() : "ADMIN";

        // Segregation of Duties: Creator cannot approve their own adjustment unless requested by SYSTEM
        if (adjustment.getRequestedBy().equalsIgnoreCase(effectiveApprover) && !"SYSTEM".equalsIgnoreCase(adjustment.getRequestedBy())) {
            throw new InvalidFinancialAdjustmentException("Segregation of duties violation: Requestor cannot approve their own adjustment");
        }

        if (Boolean.FALSE.equals(approval.getApproved())) {
            adjustment.setStatus(FinancialAdjustmentStatus.REJECTED);
            adjustment.setApprovedBy(effectiveApprover);
            adjustment.setApprovalNotes(approval.getApprovalNotes());
            adjustment.setApprovedAt(LocalDateTime.now());
            FinancialAdjustmentEntity saved = adjustmentRepository.save(adjustment);
            log.info("Financial adjustment {} REJECTED by {}", saved.getAdjustmentReference(), effectiveApprover);
            return toDto(saved);
        }

        adjustment.setStatus(FinancialAdjustmentStatus.APPROVED);
        adjustment.setApprovedBy(effectiveApprover);
        adjustment.setApprovalNotes(approval.getApprovalNotes());
        adjustment.setApprovedAt(LocalDateTime.now());

        // Determine posting direction and category based on adjustment type
        FinancialLedgerAccountCategory category;
        FinancialLedgerDirection direction;
        FinancialLedgerEntryType entryType;

        switch (adjustment.getAdjustmentType()) {
            case GOODWILL_CREDIT:
            case DISPUTE_SETTLEMENT:
            case MANUAL_CREDIT:
                category = FinancialLedgerAccountCategory.CUSTOMER_CREDIT;
                direction = FinancialLedgerDirection.CREDIT;
                entryType = FinancialLedgerEntryType.CREDIT_GRANTED;
                break;
            case MANUAL_DEBIT:
            case CREDIT_EXPIRATION:
                category = FinancialLedgerAccountCategory.CUSTOMER_CREDIT;
                direction = FinancialLedgerDirection.DEBIT;
                entryType = FinancialLedgerEntryType.ADJUSTMENT_POSTED;
                break;
            case TAX_ADJUSTMENT:
                category = FinancialLedgerAccountCategory.TAX_LIABILITY;
                direction = FinancialLedgerDirection.CREDIT;
                entryType = FinancialLedgerEntryType.ADJUSTMENT_POSTED;
                break;
            case BILLING_CORRECTION:
            default:
                category = FinancialLedgerAccountCategory.RECEIVABLES;
                direction = FinancialLedgerDirection.CREDIT;
                entryType = FinancialLedgerEntryType.ADJUSTMENT_POSTED;
                break;
        }

        String idempKey = "ADJ-POST-" + adjustment.getAdjustmentReference();
        FinancialLedgerEntryEntity postedEntry = postingService.postEntry(
                adjustment.getBillingAccountId(),
                category,
                entryType,
                direction,
                adjustment.getAmount(),
                adjustment.getCurrency(),
                idempKey,
                "ADJUSTMENT",
                adjustment.getAdjustmentReference(),
                adjustment.getReason(),
                null,
                null,
                effectiveApprover
        );

        adjustment.setLedgerEntryId(postedEntry.getId());
        adjustment.setStatus(FinancialAdjustmentStatus.POSTED);
        adjustment.setPostedAt(LocalDateTime.now());

        FinancialAdjustmentEntity saved = adjustmentRepository.save(adjustment);
        log.info("Financial adjustment {} APPROVED and POSTED as ledger entry {}",
                saved.getAdjustmentReference(), postedEntry.getEntryReference());

        return toDto(saved);
    }

    @Override
    @Transactional
    public FinancialAdjustmentResponseDto reverseAdjustment(Long adjustmentId, String reason, String actor) {
        FinancialAdjustmentEntity adjustment = adjustmentRepository.findById(adjustmentId)
                .orElseThrow(() -> new InvalidFinancialAdjustmentException("Adjustment not found with ID: " + adjustmentId));

        if (adjustment.getStatus() != FinancialAdjustmentStatus.POSTED || adjustment.getLedgerEntryId() == null) {
            throw new InvalidFinancialAdjustmentException("Only POSTED adjustments with a valid ledger entry can be reversed");
        }

        postingService.reverseEntry(adjustment.getLedgerEntryId(), reason, actor);
        adjustment.setStatus(FinancialAdjustmentStatus.REVERSED);
        FinancialAdjustmentEntity saved = adjustmentRepository.save(adjustment);

        log.info("Financial adjustment {} marked REVERSED by {}", saved.getAdjustmentReference(), actor);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FinancialAdjustmentResponseDto> listAdjustments(FinancialAdjustmentStatus status, int page, int size) {
        int sanitizedPage = Math.max(0, page);
        int sanitizedSize = (size > 0 && size <= 100) ? size : 20;

        Page<FinancialAdjustmentEntity> pageResult = (status != null)
                ? adjustmentRepository.findByStatus(status, PageRequest.of(sanitizedPage, sanitizedSize))
                : adjustmentRepository.findAll(PageRequest.of(sanitizedPage, sanitizedSize));

        return PageResponse.<FinancialAdjustmentResponseDto>builder()
                .content(pageResult.getContent().stream().map(this::toDto).collect(Collectors.toList()))
                .page(pageResult.getNumber())
                .size(pageResult.getSize())
                .totalElements(pageResult.getTotalElements())
                .totalPages(pageResult.getTotalPages())
                .first(pageResult.isFirst())
                .last(pageResult.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialAdjustmentResponseDto getAdjustment(Long adjustmentId) {
        return adjustmentRepository.findById(adjustmentId)
                .map(this::toDto)
                .orElseThrow(() -> new InvalidFinancialAdjustmentException("Adjustment not found: " + adjustmentId));
    }

    private FinancialAdjustmentResponseDto toDto(FinancialAdjustmentEntity entity) {
        return FinancialAdjustmentResponseDto.builder()
                .id(entity.getId())
                .adjustmentReference(entity.getAdjustmentReference())
                .billingAccountId(entity.getBillingAccountId())
                .adjustmentType(entity.getAdjustmentType())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .reason(entity.getReason())
                .requestedBy(entity.getRequestedBy())
                .approvedBy(entity.getApprovedBy())
                .approvalNotes(entity.getApprovalNotes())
                .ledgerEntryId(entity.getLedgerEntryId())
                .createdAt(entity.getCreatedAt())
                .approvedAt(entity.getApprovedAt())
                .postedAt(entity.getPostedAt())
                .build();
    }
}

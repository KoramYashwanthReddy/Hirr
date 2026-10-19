package com.hyrrapp.modules.billing.contract.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.contract.domain.*;
import com.hyrrapp.modules.billing.contract.dto.*;
import com.hyrrapp.modules.billing.contract.entity.*;
import com.hyrrapp.modules.billing.contract.exception.*;
import com.hyrrapp.modules.billing.contract.repository.*;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EnterpriseContractLifecycleServiceImpl implements EnterpriseContractLifecycleService {

    private final EnterpriseContractRepository contractRepository;
    private final ContractVersionRepository versionRepository;
    private final ContractApprovalRecordRepository approvalRecordRepository;
    private final ContractHistoryRepository historyRepository;
    private final ContractDocumentRepository documentRepository;
    private final SubscriptionPlanRepository planRepository;
    private final CompanyRepository companyRepository;

    private final SecureRandom random = new SecureRandom();

    @Override
    @Transactional
    public EnterpriseContractDto createDraft(CreateContractRequest request, User actor) {
        log.info("CREATING ENTERPRISE CONTRACT DRAFT: Company #{}, Plan #{} by actor {}",
                request.getCompanyId(), request.getPlanId(), actor != null ? actor.getEmail() : "SYSTEM");

        companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + request.getCompanyId()));

        SubscriptionPlanEntity plan = planRepository.findById(request.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Plan not found: " + request.getPlanId()));

        if (request.getStartDate().isAfter(request.getEndDate())) {
            throw new IllegalArgumentException("Contract start date cannot be after end date");
        }

        String contractNumber = request.getContractNumber();
        if (contractNumber == null || contractNumber.isBlank()) {
            contractNumber = generateContractNumber();
        } else {
            contractNumber = contractNumber.trim().toUpperCase();
            if (contractRepository.existsByContractNumber(contractNumber)) {
                throw new IllegalArgumentException("Contract number already exists: " + contractNumber);
            }
        }

        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank())
                ? request.getCurrency().trim().toUpperCase() : "INR";
        BillingInterval interval = request.getBillingInterval() != null ? request.getBillingInterval() : BillingInterval.ANNUAL;
        int committedSeats = (request.getCommittedSeats() != null && request.getCommittedSeats() > 0)
                ? request.getCommittedSeats() : 1;
        BigDecimal additionalSeatPrice = request.getAdditionalSeatPrice() != null
                ? request.getAdditionalSeatPrice() : BigDecimal.ZERO;
        ContractDiscountType discountType = request.getDiscountType() != null
                ? request.getDiscountType() : ContractDiscountType.NONE;
        BigDecimal discountValue = request.getDiscountValue() != null
                ? request.getDiscountValue() : BigDecimal.ZERO;

        EnterpriseContractEntity contract = EnterpriseContractEntity.builder()
                .contractNumber(contractNumber)
                .companyId(request.getCompanyId())
                .billingAccountId(request.getBillingAccountId())
                .title(request.getTitle())
                .description(request.getDescription())
                .contractType(request.getContractType() != null ? request.getContractType() : ContractType.NEW)
                .status(ContractStatus.DRAFT)
                .currency(currency)
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .renewalDate(request.getRenewalDate() != null ? request.getRenewalDate() : request.getEndDate())
                .renewalPolicy(request.getRenewalPolicy() != null ? request.getRenewalPolicy() : ContractRenewalPolicy.MANUAL_RENEW)
                .paymentTerms(request.getPaymentTerms() != null ? request.getPaymentTerms() : ContractPaymentTerms.NET_30)
                .billingInterval(interval)
                .planId(plan.getId())
                .planVersionId(request.getPlanVersionId())
                .customPlanName(request.getCustomPlanName())
                .committedSeats(committedSeats)
                .additionalSeatPrice(additionalSeatPrice)
                .negotiatedPrice(request.getNegotiatedPrice())
                .discountType(discountType)
                .discountValue(discountValue)
                .minimumFinancialCommitment(request.getMinimumFinancialCommitment())
                .overageTermsJson(request.getOverageTermsJson())
                .taxConfigJson(request.getTaxConfigJson())
                .contractOwnerEmail(request.getContractOwnerEmail())
                .salesRepEmail(request.getSalesRepEmail())
                .financeReviewerEmail(request.getFinanceReviewerEmail())
                .internalNotes(request.getInternalNotes())
                .currentVersionNumber(1)
                .createdByUserId(actor != null ? actor.getId() : null)
                .createdByEmail(actor != null ? actor.getEmail() : "SYSTEM")
                .updatedByEmail(actor != null ? actor.getEmail() : "SYSTEM")
                .build();

        EnterpriseContractEntity saved = contractRepository.save(contract);

        // Create initial draft version
        ContractVersionEntity version = ContractVersionEntity.builder()
                .contractId(saved.getId())
                .versionNumber(1)
                .status(ContractVersionStatus.DRAFT)
                .planId(saved.getPlanId())
                .planVersionId(saved.getPlanVersionId())
                .customPlanName(saved.getCustomPlanName())
                .currency(saved.getCurrency())
                .billingInterval(saved.getBillingInterval())
                .negotiatedPrice(saved.getNegotiatedPrice())
                .committedSeats(saved.getCommittedSeats())
                .additionalSeatPrice(saved.getAdditionalSeatPrice())
                .discountType(saved.getDiscountType())
                .discountValue(saved.getDiscountValue())
                .effectiveStartDate(saved.getStartDate())
                .effectiveEndDate(saved.getEndDate())
                .changeReason("Initial contract draft")
                .createdByUserId(actor != null ? actor.getId() : null)
                .createdByEmail(actor != null ? actor.getEmail() : "SYSTEM")
                .build();

        ContractVersionEntity savedVersion = versionRepository.save(version);
        saved.setActiveVersionId(savedVersion.getId());
        contractRepository.save(saved);

        recordHistory(saved.getId(), savedVersion.getId(), ContractAction.CREATED,
                actor, null, ContractStatus.DRAFT, "Contract draft created", null);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto updateDraft(Long contractId, UpdateContractRequest request, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        if (!contract.getStatus().isEditable()) {
            throw new InvalidContractStateTransitionException("Only DRAFT contracts can be edited. Current status: " + contract.getStatus());
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) contract.setTitle(request.getTitle());
        if (request.getDescription() != null) contract.setDescription(request.getDescription());
        if (request.getContractType() != null) contract.setContractType(request.getContractType());
        if (request.getCurrency() != null && !request.getCurrency().isBlank()) contract.setCurrency(request.getCurrency().trim().toUpperCase());
        if (request.getStartDate() != null) contract.setStartDate(request.getStartDate());
        if (request.getEndDate() != null) contract.setEndDate(request.getEndDate());
        if (request.getRenewalDate() != null) contract.setRenewalDate(request.getRenewalDate());
        if (request.getRenewalPolicy() != null) contract.setRenewalPolicy(request.getRenewalPolicy());
        if (request.getPaymentTerms() != null) contract.setPaymentTerms(request.getPaymentTerms());
        if (request.getBillingInterval() != null) contract.setBillingInterval(request.getBillingInterval());
        if (request.getPlanId() != null) contract.setPlanId(request.getPlanId());
        if (request.getPlanVersionId() != null) contract.setPlanVersionId(request.getPlanVersionId());
        if (request.getCustomPlanName() != null) contract.setCustomPlanName(request.getCustomPlanName());
        if (request.getCommittedSeats() != null && request.getCommittedSeats() > 0) contract.setCommittedSeats(request.getCommittedSeats());
        if (request.getAdditionalSeatPrice() != null) contract.setAdditionalSeatPrice(request.getAdditionalSeatPrice());
        if (request.getNegotiatedPrice() != null) contract.setNegotiatedPrice(request.getNegotiatedPrice());
        if (request.getDiscountType() != null) contract.setDiscountType(request.getDiscountType());
        if (request.getDiscountValue() != null) contract.setDiscountValue(request.getDiscountValue());
        if (request.getMinimumFinancialCommitment() != null) contract.setMinimumFinancialCommitment(request.getMinimumFinancialCommitment());
        if (request.getOverageTermsJson() != null) contract.setOverageTermsJson(request.getOverageTermsJson());
        if (request.getTaxConfigJson() != null) contract.setTaxConfigJson(request.getTaxConfigJson());
        if (request.getContractOwnerEmail() != null) contract.setContractOwnerEmail(request.getContractOwnerEmail());
        if (request.getSalesRepEmail() != null) contract.setSalesRepEmail(request.getSalesRepEmail());
        if (request.getFinanceReviewerEmail() != null) contract.setFinanceReviewerEmail(request.getFinanceReviewerEmail());
        if (request.getInternalNotes() != null) contract.setInternalNotes(request.getInternalNotes());

        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        // Also update draft version
        Optional<ContractVersionEntity> draftVerOpt = versionRepository.findByContractIdAndVersionNumber(contract.getId(), contract.getCurrentVersionNumber());
        if (draftVerOpt.isPresent()) {
            ContractVersionEntity ver = draftVerOpt.get();
            if (ver.getStatus() == ContractVersionStatus.DRAFT) {
                ver.setPlanId(contract.getPlanId());
                ver.setPlanVersionId(contract.getPlanVersionId());
                ver.setCustomPlanName(contract.getCustomPlanName());
                ver.setCurrency(contract.getCurrency());
                ver.setBillingInterval(contract.getBillingInterval());
                ver.setNegotiatedPrice(contract.getNegotiatedPrice());
                ver.setCommittedSeats(contract.getCommittedSeats());
                ver.setAdditionalSeatPrice(contract.getAdditionalSeatPrice());
                ver.setDiscountType(contract.getDiscountType());
                ver.setDiscountValue(contract.getDiscountValue());
                ver.setEffectiveStartDate(contract.getStartDate());
                ver.setEffectiveEndDate(contract.getEndDate());
                versionRepository.save(ver);
            }
        }

        EnterpriseContractEntity saved = contractRepository.save(contract);
        recordHistory(saved.getId(), saved.getActiveVersionId(), ContractAction.UPDATED,
                actor, ContractStatus.DRAFT, ContractStatus.DRAFT, "Contract draft terms updated", null);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto submitForApproval(Long contractId, SubmitContractRequest request, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        if (!contract.getStatus().canSubmitForReview()) {
            throw new InvalidContractStateTransitionException("Contract cannot be submitted from status: " + contract.getStatus());
        }

        ContractStatus previousStatus = contract.getStatus();
        contract.setStatus(ContractStatus.PENDING_APPROVAL);
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        EnterpriseContractEntity saved = contractRepository.save(contract);

        recordApproval(saved.getId(), saved.getActiveVersionId(), "SUBMIT", actor, "PENDING",
                request != null ? request.getComments() : "Submitted for formal approval");

        recordHistory(saved.getId(), saved.getActiveVersionId(), ContractAction.SUBMITTED,
                actor, previousStatus, ContractStatus.PENDING_APPROVAL, "Submitted for approval",
                request != null ? request.getComments() : null);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto reviewContract(Long contractId, ReviewContractRequest request, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        if (contract.getStatus() != ContractStatus.PENDING_APPROVAL && contract.getStatus() != ContractStatus.PENDING_REVIEW) {
            throw new InvalidContractStateTransitionException("Contract is not in reviewable state: " + contract.getStatus());
        }

        ContractStatus previousStatus = contract.getStatus();
        if (request.isRequestChanges()) {
            contract.setStatus(ContractStatus.DRAFT);
        } else {
            contract.setStatus(ContractStatus.PENDING_APPROVAL);
        }

        contract.setFinanceReviewerEmail(actor != null ? actor.getEmail() : contract.getFinanceReviewerEmail());
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        EnterpriseContractEntity saved = contractRepository.save(contract);

        recordApproval(saved.getId(), saved.getActiveVersionId(), "REVIEW", actor,
                request.isRequestChanges() ? "CHANGES_REQUESTED" : "REVIEWED", request.getComments());

        recordHistory(saved.getId(), saved.getActiveVersionId(), ContractAction.REVIEWED,
                actor, previousStatus, saved.getStatus(),
                request.isRequestChanges() ? "Reviewer requested changes" : "Review completed",
                request.getComments());

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto approveContract(Long contractId, ApproveContractRequest request, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        if (!contract.getStatus().canApprove()) {
            throw new InvalidContractStateTransitionException("Contract cannot be approved from status: " + contract.getStatus());
        }

        // Enforce Separation of Duties: Contract creator cannot approve their own contract
        if (actor != null && contract.getCreatedByUserId() != null && actor.getId().equals(contract.getCreatedByUserId())) {
            log.warn("SEPARATION OF DUTIES VIOLATION: User {} attempted to self-approve contract {}",
                    actor.getEmail(), contract.getContractNumber());
            throw new ContractSeparationOfDutiesViolationException(
                    "Separation of duties violation: The contract creator cannot approve their own commercial contract.");
        }

        LocalDateTime now = LocalDateTime.now();
        ContractStatus previousStatus = contract.getStatus();

        // Check if effective date is today/past or future
        ContractStatus newStatus;
        if (contract.getStartDate().isAfter(now)) {
            newStatus = ContractStatus.SCHEDULED;
        } else {
            newStatus = ContractStatus.ACTIVE;
            contract.setActivatedAt(now);
        }

        contract.setStatus(newStatus);
        contract.setApprovedAt(now);
        contract.setApprovedByUserId(actor != null ? actor.getId() : null);
        contract.setApprovedByEmail(actor != null ? actor.getEmail() : "SYSTEM");
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        // Approve the active version and mark as immutable
        Optional<ContractVersionEntity> activeVerOpt = versionRepository.findByContractIdAndVersionNumber(
                contract.getId(), contract.getCurrentVersionNumber());
        if (activeVerOpt.isPresent()) {
            ContractVersionEntity ver = activeVerOpt.get();
            ver.setStatus(ContractVersionStatus.APPROVED);
            ver.setApprovedAt(now);
            ver.setApprovedByUserId(actor != null ? actor.getId() : null);
            ver.setApprovedByEmail(actor != null ? actor.getEmail() : "SYSTEM");
            versionRepository.save(ver);
        }

        EnterpriseContractEntity saved = contractRepository.save(contract);

        recordApproval(saved.getId(), saved.getActiveVersionId(), "APPROVE", actor, "APPROVED",
                request != null ? request.getComments() : "Approved commercial terms");

        recordHistory(saved.getId(), saved.getActiveVersionId(), ContractAction.APPROVED,
                actor, previousStatus, newStatus, "Contract approved and finalized",
                request != null ? request.getComments() : null);

        log.info("ENTERPRISE CONTRACT APPROVED: {} transitioned from {} to {}",
                saved.getContractNumber(), previousStatus, newStatus);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto rejectContract(Long contractId, RejectContractRequest request, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        if (!contract.getStatus().canReject()) {
            throw new InvalidContractStateTransitionException("Contract cannot be rejected from status: " + contract.getStatus());
        }

        ContractStatus previousStatus = contract.getStatus();
        contract.setStatus(ContractStatus.REJECTED);
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        EnterpriseContractEntity saved = contractRepository.save(contract);

        recordApproval(saved.getId(), saved.getActiveVersionId(), "REJECT", actor, "REJECTED", request.getReason());

        recordHistory(saved.getId(), saved.getActiveVersionId(), ContractAction.REJECTED,
                actor, previousStatus, ContractStatus.REJECTED, "Contract rejected: " + request.getReason(), null);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto publishVersion(Long contractId, Long versionId, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        ContractVersionEntity targetVersion = versionRepository.findById(versionId)
                .orElseThrow(() -> new IllegalArgumentException("Contract version not found: " + versionId));

        if (!targetVersion.getContractId().equals(contractId)) {
            throw new IllegalArgumentException("Version does not belong to contract: " + contractId);
        }

        LocalDateTime now = LocalDateTime.now();

        // Mark previous active versions as SUPERSEDED
        List<ContractVersionEntity> allVersions = versionRepository.findByContractIdOrderByVersionNumberDesc(contractId);
        for (ContractVersionEntity v : allVersions) {
            if (!v.getId().equals(versionId) && v.getStatus() == ContractVersionStatus.APPROVED) {
                v.setStatus(ContractVersionStatus.SUPERSEDED);
                versionRepository.save(v);
            }
        }

        targetVersion.setStatus(ContractVersionStatus.APPROVED);
        targetVersion.setApprovedAt(now);
        targetVersion.setApprovedByEmail(actor != null ? actor.getEmail() : "SYSTEM");
        versionRepository.save(targetVersion);

        // Synchronize contract terms with published version
        contract.setActiveVersionId(targetVersion.getId());
        contract.setCurrentVersionNumber(targetVersion.getVersionNumber());
        contract.setPlanId(targetVersion.getPlanId());
        contract.setPlanVersionId(targetVersion.getPlanVersionId());
        contract.setCustomPlanName(targetVersion.getCustomPlanName());
        contract.setCurrency(targetVersion.getCurrency());
        contract.setBillingInterval(targetVersion.getBillingInterval());
        contract.setNegotiatedPrice(targetVersion.getNegotiatedPrice());
        contract.setCommittedSeats(targetVersion.getCommittedSeats());
        contract.setAdditionalSeatPrice(targetVersion.getAdditionalSeatPrice());
        contract.setDiscountType(targetVersion.getDiscountType());
        contract.setDiscountValue(targetVersion.getDiscountValue());
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        if (contract.getStatus() == ContractStatus.SCHEDULED && !contract.getStartDate().isAfter(now)) {
            contract.setStatus(ContractStatus.ACTIVE);
            contract.setActivatedAt(now);
        }

        EnterpriseContractEntity saved = contractRepository.save(contract);

        recordHistory(saved.getId(), targetVersion.getId(), ContractAction.PUBLISHED,
                actor, saved.getStatus(), saved.getStatus(),
                "Published version #" + targetVersion.getVersionNumber() + " as authoritative commercial terms", null);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto suspendContract(Long contractId, SuspendContractRequest request, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        if (!contract.getStatus().canSuspend()) {
            throw new InvalidContractStateTransitionException("Contract cannot be suspended from status: " + contract.getStatus());
        }

        ContractStatus previousStatus = contract.getStatus();
        contract.setStatus(ContractStatus.SUSPENDED);
        contract.setSuspendedAt(LocalDateTime.now());
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        EnterpriseContractEntity saved = contractRepository.save(contract);

        recordHistory(saved.getId(), saved.getActiveVersionId(), ContractAction.SUSPENDED,
                actor, previousStatus, ContractStatus.SUSPENDED, request.getReason(), null);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto resumeContract(Long contractId, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        if (!contract.getStatus().canResume()) {
            throw new InvalidContractStateTransitionException("Contract cannot be resumed from status: " + contract.getStatus());
        }

        ContractStatus previousStatus = contract.getStatus();
        contract.setStatus(ContractStatus.ACTIVE);
        contract.setSuspendedAt(null);
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        EnterpriseContractEntity saved = contractRepository.save(contract);

        recordHistory(saved.getId(), saved.getActiveVersionId(), ContractAction.RESUMED,
                actor, previousStatus, ContractStatus.ACTIVE, "Contract resumed from suspension", null);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto terminateContract(Long contractId, TerminateContractRequest request, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        if (!contract.getStatus().canTerminate()) {
            throw new InvalidContractStateTransitionException("Contract cannot be terminated from status: " + contract.getStatus());
        }

        ContractStatus previousStatus = contract.getStatus();
        contract.setStatus(ContractStatus.TERMINATED);
        contract.setTerminatedAt(LocalDateTime.now());
        contract.setTerminationReason(request.getReason());
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        EnterpriseContractEntity saved = contractRepository.save(contract);

        recordHistory(saved.getId(), saved.getActiveVersionId(), ContractAction.TERMINATED,
                actor, previousStatus, ContractStatus.TERMINATED, request.getReason(), null);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public EnterpriseContractDto cancelContract(Long contractId, String reason, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        if (!contract.getStatus().canCancel()) {
            throw new InvalidContractStateTransitionException("Contract cannot be cancelled from status: " + contract.getStatus());
        }

        ContractStatus previousStatus = contract.getStatus();
        contract.setStatus(ContractStatus.CANCELLED);
        contract.setTerminationReason(reason);
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");

        EnterpriseContractEntity saved = contractRepository.save(contract);

        recordHistory(saved.getId(), saved.getActiveVersionId(), ContractAction.CANCELLED,
                actor, previousStatus, ContractStatus.CANCELLED, reason, null);

        return mapToDto(saved, true);
    }

    @Override
    @Transactional
    public ContractVersionDto createAmendmentVersion(Long contractId, CreateContractVersionRequest request, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        // Create a new version
        int nextVersionNumber = contract.getCurrentVersionNumber() + 1;

        ContractVersionEntity newVersion = ContractVersionEntity.builder()
                .contractId(contract.getId())
                .versionNumber(nextVersionNumber)
                .status(ContractVersionStatus.DRAFT)
                .planId(request.getPlanId() != null ? request.getPlanId() : contract.getPlanId())
                .planVersionId(request.getPlanVersionId() != null ? request.getPlanVersionId() : contract.getPlanVersionId())
                .customPlanName(request.getCustomPlanName() != null ? request.getCustomPlanName() : contract.getCustomPlanName())
                .currency(request.getCurrency() != null ? request.getCurrency().trim().toUpperCase() : contract.getCurrency())
                .billingInterval(request.getBillingInterval() != null ? request.getBillingInterval() : contract.getBillingInterval())
                .negotiatedPrice(request.getNegotiatedPrice())
                .committedSeats(request.getCommittedSeats() != null ? request.getCommittedSeats() : contract.getCommittedSeats())
                .additionalSeatPrice(request.getAdditionalSeatPrice() != null ? request.getAdditionalSeatPrice() : contract.getAdditionalSeatPrice())
                .discountType(request.getDiscountType() != null ? request.getDiscountType() : contract.getDiscountType())
                .discountValue(request.getDiscountValue() != null ? request.getDiscountValue() : contract.getDiscountValue())
                .effectiveStartDate(request.getEffectiveStartDate())
                .effectiveEndDate(request.getEffectiveEndDate())
                .changeReason(request.getChangeReason())
                .previousVersionId(contract.getActiveVersionId())
                .createdByUserId(actor != null ? actor.getId() : null)
                .createdByEmail(actor != null ? actor.getEmail() : "SYSTEM")
                .build();

        ContractVersionEntity saved = versionRepository.save(newVersion);

        contract.setCurrentVersionNumber(nextVersionNumber);
        contract.setContractType(ContractType.AMENDMENT);
        contract.setUpdatedByEmail(actor != null ? actor.getEmail() : "SYSTEM");
        contractRepository.save(contract);

        recordHistory(contract.getId(), saved.getId(), ContractAction.AMENDED,
                actor, contract.getStatus(), contract.getStatus(),
                "Created amendment version #" + nextVersionNumber + ": " + request.getChangeReason(), null);

        return mapVersionToDto(saved);
    }

    @Override
    @Transactional
    public ContractDocumentDto uploadDocument(Long contractId, String docName, String docType, String url, Long sizeBytes, User actor) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));

        ContractDocumentEntity document = ContractDocumentEntity.builder()
                .contractId(contract.getId())
                .documentName(docName)
                .documentType(docType != null ? docType : "AGREEMENT")
                .fileUrl(url)
                .fileSizeBytes(sizeBytes)
                .uploadedByUserId(actor != null ? actor.getId() : null)
                .uploadedByEmail(actor != null ? actor.getEmail() : "SYSTEM")
                .build();

        ContractDocumentEntity saved = documentRepository.save(document);

        recordHistory(contract.getId(), contract.getActiveVersionId(), ContractAction.DOCUMENT_UPLOADED,
                actor, contract.getStatus(), contract.getStatus(),
                "Document uploaded: " + docName + " (" + docType + ")", null);

        return ContractDocumentDto.builder()
                .id(saved.getId())
                .contractId(saved.getContractId())
                .documentName(saved.getDocumentName())
                .documentType(saved.getDocumentType())
                .fileUrl(saved.getFileUrl())
                .fileSizeBytes(saved.getFileSizeBytes())
                .uploadedByEmail(saved.getUploadedByEmail())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EnterpriseContractDto getContractById(Long contractId, boolean isPlatformAdmin) {
        EnterpriseContractEntity contract = contractRepository.findById(contractId)
                .orElseThrow(() -> new ContractNotFoundException(contractId));
        return mapToDto(contract, isPlatformAdmin);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnterpriseContractDto> getContractsByCompany(Long companyId, boolean isPlatformAdmin) {
        return contractRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(c -> mapToDto(c, isPlatformAdmin))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EnterpriseContractDto> searchContracts(
            Long companyId,
            ContractStatus status,
            String search,
            Pageable pageable,
            boolean isPlatformAdmin) {

        List<EnterpriseContractEntity> all;
        if (companyId != null) {
            all = contractRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
        } else if (status != null) {
            all = contractRepository.findByStatus(status, pageable).getContent();
        } else {
            all = contractRepository.findAll(pageable).getContent();
        }

        if (status != null && companyId != null) {
            all = all.stream().filter(c -> c.getStatus() == status).collect(Collectors.toList());
        }

        if (search != null && !search.isBlank()) {
            String q = search.trim().toLowerCase();
            all = all.stream()
                    .filter(c -> (c.getContractNumber() != null && c.getContractNumber().toLowerCase().contains(q))
                            || (c.getTitle() != null && c.getTitle().toLowerCase().contains(q))
                            || (c.getContractOwnerEmail() != null && c.getContractOwnerEmail().toLowerCase().contains(q)))
                    .collect(Collectors.toList());
        }

        List<EnterpriseContractDto> dtos = all.stream()
                .map(c -> mapToDto(c, isPlatformAdmin))
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, dtos.size());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EnterpriseContractDto> getPendingApprovals(Pageable pageable) {
        List<ContractStatus> pendingStatuses = List.of(ContractStatus.PENDING_APPROVAL, ContractStatus.PENDING_REVIEW);
        return contractRepository.findByStatusIn(pendingStatuses, pageable)
                .map(c -> mapToDto(c, true));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnterpriseContractDto> getExpiringContracts(int daysAhead) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime threshold = now.plusDays(daysAhead);
        return contractRepository.findExpiringSoon(now, threshold).stream()
                .map(c -> mapToDto(c, true))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContractVersionDto> getVersions(Long contractId) {
        return versionRepository.findByContractIdOrderByVersionNumberDesc(contractId).stream()
                .map(this::mapVersionToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ContractVersionDto getVersion(Long contractId, Long versionId) {
        ContractVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new IllegalArgumentException("Version not found: " + versionId));
        if (!version.getContractId().equals(contractId)) {
            throw new IllegalArgumentException("Version does not belong to contract: " + contractId);
        }
        return mapVersionToDto(version);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContractHistoryDto> getHistory(Long contractId) {
        return historyRepository.findByContractIdOrderByCreatedAtDesc(contractId).stream()
                .map(h -> ContractHistoryDto.builder()
                        .id(h.getId())
                        .contractId(h.getContractId())
                        .versionId(h.getVersionId())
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
    public List<ContractDocumentDto> getDocuments(Long contractId) {
        return documentRepository.findByContractIdOrderByCreatedAtDesc(contractId).stream()
                .map(d -> ContractDocumentDto.builder()
                        .id(d.getId())
                        .contractId(d.getContractId())
                        .documentName(d.getDocumentName())
                        .documentType(d.getDocumentType())
                        .fileUrl(d.getFileUrl())
                        .fileSizeBytes(d.getFileSizeBytes())
                        .uploadedByEmail(d.getUploadedByEmail())
                        .createdAt(d.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ContractDashboardSummaryDto getDashboardSummary() {
        long total = contractRepository.count();
        long draft = contractRepository.countByStatus(ContractStatus.DRAFT);
        long pending = contractRepository.countByStatus(ContractStatus.PENDING_APPROVAL)
                + contractRepository.countByStatus(ContractStatus.PENDING_REVIEW);
        long scheduled = contractRepository.countByStatus(ContractStatus.SCHEDULED);
        long active = contractRepository.countByStatus(ContractStatus.ACTIVE);
        long suspended = contractRepository.countByStatus(ContractStatus.SUSPENDED);
        long expired = contractRepository.countByStatus(ContractStatus.EXPIRED);
        long terminated = contractRepository.countByStatus(ContractStatus.TERMINATED);

        LocalDateTime now = LocalDateTime.now();
        long expiringSoon = contractRepository.findExpiringSoon(now, now.plusDays(30)).size();

        return ContractDashboardSummaryDto.builder()
                .totalContracts(total)
                .draftContracts(draft)
                .pendingApprovalContracts(pending)
                .scheduledContracts(scheduled)
                .activeContracts(active)
                .expiringSoonContracts(expiringSoon)
                .suspendedContracts(suspended)
                .expiredContracts(expired)
                .terminatedContracts(terminated)
                .build();
    }

    @Override
    @Transactional
    public void processScheduledActivationsAndExpirations() {
        LocalDateTime now = LocalDateTime.now();

        // 1. Activate scheduled contracts whose start date is reached
        List<EnterpriseContractEntity> readyToActivate = contractRepository.findScheduledReadyToActivate(now);
        for (EnterpriseContractEntity c : readyToActivate) {
            log.info("AUTOMATED LIFECYCLE: Activating scheduled contract {}", c.getContractNumber());
            c.setStatus(ContractStatus.ACTIVE);
            c.setActivatedAt(now);
            contractRepository.save(c);

            recordHistory(c.getId(), c.getActiveVersionId(), ContractAction.ACTIVATED,
                    null, ContractStatus.SCHEDULED, ContractStatus.ACTIVE,
                    "Automated effective-date activation", null);
        }

        // 2. Expire active contracts whose end date has passed
        List<EnterpriseContractEntity> activeExpired = contractRepository.findActiveExpired(now);
        for (EnterpriseContractEntity c : activeExpired) {
            log.info("AUTOMATED LIFECYCLE: Expiring active contract {}", c.getContractNumber());
            c.setStatus(ContractStatus.EXPIRED);
            contractRepository.save(c);

            recordHistory(c.getId(), c.getActiveVersionId(), ContractAction.EXPIRED,
                    null, ContractStatus.ACTIVE, ContractStatus.EXPIRED,
                    "Automated end-date expiration", null);
        }
    }

    private void recordApproval(Long contractId, Long versionId, String action, User actor, String decision, String comments) {
        ContractApprovalRecordEntity rec = ContractApprovalRecordEntity.builder()
                .contractId(contractId)
                .versionId(versionId)
                .action(action)
                .actorId(actor != null ? actor.getId() : null)
                .actorEmail(actor != null ? actor.getEmail() : "SYSTEM")
                .decision(decision)
                .comments(comments)
                .build();
        approvalRecordRepository.save(rec);
    }

    private void recordHistory(Long contractId, Long versionId, ContractAction action, User actor,
                               ContractStatus prev, ContractStatus next, String reason, String details) {
        ContractHistoryEntity hist = ContractHistoryEntity.builder()
                .contractId(contractId)
                .versionId(versionId)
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

    private String generateContractNumber() {
        String year = DateTimeFormatter.ofPattern("yyyy").format(LocalDateTime.now());
        int randNum = 10000 + random.nextInt(90000);
        return "CTR-" + year + "-" + randNum;
    }

    private EnterpriseContractDto mapToDto(EnterpriseContractEntity c, boolean isPlatformAdmin) {
        String companyName = companyRepository.findById(c.getCompanyId())
                .map(Company::getName)
                .orElse("Company #" + c.getCompanyId());

        String planName = c.getCustomPlanName();
        String planCode = null;
        if (c.getPlanId() != null) {
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(c.getPlanId());
            if (planOpt.isPresent()) {
                if (planName == null || planName.isBlank()) {
                    planName = planOpt.get().getName();
                }
                planCode = planOpt.get().getCode();
            }
        }

        return EnterpriseContractDto.builder()
                .id(c.getId())
                .contractNumber(c.getContractNumber())
                .companyId(c.getCompanyId())
                .companyName(companyName)
                .billingAccountId(c.getBillingAccountId())
                .title(c.getTitle())
                .description(c.getDescription())
                .contractType(c.getContractType())
                .status(c.getStatus())
                .currency(c.getCurrency())
                .startDate(c.getStartDate())
                .endDate(c.getEndDate())
                .renewalDate(c.getRenewalDate())
                .renewalPolicy(c.getRenewalPolicy())
                .paymentTerms(c.getPaymentTerms())
                .billingInterval(c.getBillingInterval())
                .planId(c.getPlanId())
                .planName(planName)
                .planCode(planCode)
                .planVersionId(c.getPlanVersionId())
                .customPlanName(c.getCustomPlanName())
                .committedSeats(c.getCommittedSeats())
                .additionalSeatPrice(c.getAdditionalSeatPrice())
                .negotiatedPrice(c.getNegotiatedPrice())
                .discountType(c.getDiscountType())
                .discountValue(c.getDiscountValue())
                .minimumFinancialCommitment(c.getMinimumFinancialCommitment())
                .overageTermsJson(c.getOverageTermsJson())
                .taxConfigJson(c.getTaxConfigJson())
                .contractOwnerEmail(c.getContractOwnerEmail())
                .salesRepEmail(c.getSalesRepEmail())
                .financeReviewerEmail(c.getFinanceReviewerEmail())
                .internalNotes(isPlatformAdmin ? c.getInternalNotes() : null) // Strictly masked for non-platform admins
                .currentVersionNumber(c.getCurrentVersionNumber())
                .activeVersionId(c.getActiveVersionId())
                .approvedAt(c.getApprovedAt())
                .approvedByEmail(c.getApprovedByEmail())
                .activatedAt(c.getActivatedAt())
                .suspendedAt(c.getSuspendedAt())
                .terminatedAt(c.getTerminatedAt())
                .terminationReason(c.getTerminationReason())
                .createdByEmail(c.getCreatedByEmail())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .version(c.getVersion())
                .build();
    }

    private ContractVersionDto mapVersionToDto(ContractVersionEntity v) {
        String planName = v.getCustomPlanName();
        String planCode = null;
        if (v.getPlanId() != null) {
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(v.getPlanId());
            if (planOpt.isPresent()) {
                if (planName == null || planName.isBlank()) {
                    planName = planOpt.get().getName();
                }
                planCode = planOpt.get().getCode();
            }
        }

        return ContractVersionDto.builder()
                .id(v.getId())
                .contractId(v.getContractId())
                .versionNumber(v.getVersionNumber())
                .status(v.getStatus())
                .planId(v.getPlanId())
                .planName(planName)
                .planCode(planCode)
                .planVersionId(v.getPlanVersionId())
                .customPlanName(v.getCustomPlanName())
                .currency(v.getCurrency())
                .billingInterval(v.getBillingInterval())
                .negotiatedPrice(v.getNegotiatedPrice())
                .committedSeats(v.getCommittedSeats())
                .additionalSeatPrice(v.getAdditionalSeatPrice())
                .discountType(v.getDiscountType())
                .discountValue(v.getDiscountValue())
                .effectiveStartDate(v.getEffectiveStartDate())
                .effectiveEndDate(v.getEffectiveEndDate())
                .changeReason(v.getChangeReason())
                .previousVersionId(v.getPreviousVersionId())
                .approvedByEmail(v.getApprovedByEmail())
                .approvedAt(v.getApprovedAt())
                .createdByEmail(v.getCreatedByEmail())
                .createdAt(v.getCreatedAt())
                .build();
    }
}

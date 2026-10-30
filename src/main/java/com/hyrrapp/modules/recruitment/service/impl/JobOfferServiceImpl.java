package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.ApplicationDocument;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.entity.JobOfferAction;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.ApplicationDocumentRepository;
import com.hyrrapp.modules.recruitment.repository.JobOfferActionRepository;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.recruitment.service.CompensationRulesEngine;
import com.hyrrapp.modules.recruitment.service.HiringDecisionEngine;
import com.hyrrapp.modules.recruitment.service.JobOfferService;
import com.hyrrapp.modules.recruitment.service.OfferLetterPdfGenerator;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobOfferServiceImpl implements JobOfferService {

    private final JobOfferRepository jobOfferRepository;
    private final JobOfferActionRepository jobOfferActionRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final HiringDecisionEngine hiringDecisionEngine;
    private final CompensationRulesEngine compensationRulesEngine;
    private final OfferLetterPdfGenerator offerLetterPdfGenerator;
    private final ApplicationDocumentRepository applicationDocumentRepository;
    private final ProfileDocumentStorageService profileDocumentStorageService;
    private final ObjectProvider<NotificationService> notificationServiceProvider;
    private final ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;
    @Autowired(required = false)
    @Setter
    private ObjectProvider<TransactionalOutboxService> transactionalOutboxServiceProvider;

    private User getAuthenticatedUser(String username) {
        User user = userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist"));

        if (user.getRole() == Role.USER) {
            throw new UnauthorizedException("Access denied: candidate accounts cannot manage recruitment offers");
        }
        return user;
    }

    private boolean isCompanyApprover(User user, Long companyId) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        return memberships.stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .filter(m -> m.getCompany() != null && m.getCompany().getId().equals(companyId))
                .anyMatch(m -> m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN);
    }

    private String resolveActorRoleName(User user, Long companyId) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return user.getRole().name();
        }
        return companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .filter(m -> m.getCompany() != null && m.getCompany().getId().equals(companyId))
                .map(m -> m.getRole().name())
                .findFirst()
                .orElse(user.getRole() != null ? user.getRole().name() : "RECRUITER");
    }

    @Override
    @Transactional(readOnly = true)
    public CompensationValidationResult validateCompensation(Long companyId, CompensationValidationRequest request, String username) {
        getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        if (request == null || request.getJobId() == null) {
            throw new BadRequestException("Job ID and compensation parameters are required");
        }

        return compensationRulesEngine.validateCompensation(
                request.getJobId(),
                request.getBaseSalary(),
                request.getCurrency(),
                request.getPayPeriod(),
                request.getVariableCompensation(),
                request.getSignOnBonus()
        );
    }

    @Override
    @Transactional
    public JobOfferDto createOfferDraft(Long companyId, JobOfferCreateRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        OfferEligibilityResponse eligibility = validateOfferEligibility(companyId, request.getApplicationId(), username);

        JobApplication application = jobApplicationRepository.findById(request.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + request.getApplicationId()));

        // Check if an un-superseded draft already exists
        JobOffer offer = jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(application.getId())
                .filter(o -> o.getStatus() == OfferStatus.DRAFT)
                .orElse(JobOffer.builder()
                        .applicationId(application.getId())
                        .jobId(application.getJobId())
                        .companyId(companyId)
                        .candidateId(application.getUserId() != null ? application.getUserId() : (application.getUser() != null ? application.getUser().getId() : null))
                        .createdByUserId(user.getId())
                        .build());

        populateOfferFieldsFromRequest(offer, request);
        offer.setStatus(OfferStatus.DRAFT);
        offer.setDecisionId(eligibility.getDecisionId());

        JobOffer saved = jobOfferRepository.save(offer);

        recordAction(saved.getId(), JobOfferActionType.DRAFT_CREATED, user, companyId,
                null, OfferStatus.DRAFT.name(), "Offer draft saved by " + user.getEmail());

        log.info("Saved offer draft ID {} for application ID {} by user {}", saved.getId(), application.getId(), user.getEmail());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public JobOfferDto submitOffer(Long companyId, JobOfferCreateRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        OfferEligibilityResponse eligibility = validateOfferEligibility(companyId, request.getApplicationId(), username);

        JobApplication application = jobApplicationRepository.findById(request.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + request.getApplicationId()));

        // Check duplicate active offers
        Optional<JobOffer> existingActive = jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(application.getId());
        if (existingActive.isPresent()) {
            JobOffer existing = existingActive.get();
            if (existing.getStatus() == OfferStatus.PENDING_APPROVAL) {
                throw new BadRequestException("An offer (ID #" + existing.getId() + ") is already pending approval. Use supersede to replace it.");
            }
            if (existing.getStatus() == OfferStatus.APPROVED || existing.getStatus() == OfferStatus.EXTENDED) {
                throw new BadRequestException("An approved offer (ID #" + existing.getId() + ") is already active. Use supersede to revise it.");
            }
        }

        // Validate compensation
        CompensationValidationResult compVal = compensationRulesEngine.validateCompensation(
                application.getJobId(),
                request.getBaseSalary(),
                request.getCurrency(),
                request.getPayPeriod(),
                request.getVariableCompensation(),
                request.getSignOnBonus()
        );

        if (Boolean.TRUE.equals(compVal.getIsOutOfRange())) {
            if (request.getCompensationExceptionReason() == null || request.getCompensationExceptionReason().isBlank()) {
                throw new BadRequestException("Proposed base salary is out of approved job posting range. Documented compensation exception reason is required.");
            }
        }

        boolean approver = isCompanyApprover(user, companyId);
        boolean hasException = Boolean.TRUE.equals(compVal.getRequiresCompensationException());
        boolean requiresApproval = Boolean.TRUE.equals(request.getRequiresApproval()) || !approver || hasException;

        OfferStatus status = requiresApproval ? OfferStatus.PENDING_APPROVAL : OfferStatus.APPROVED;

        JobOffer offer = existingActive
                .filter(o -> o.getStatus() == OfferStatus.DRAFT || o.getStatus() == OfferStatus.RETURNED_FOR_REVISION)
                .orElse(JobOffer.builder()
                        .applicationId(application.getId())
                        .jobId(application.getJobId())
                        .companyId(companyId)
                        .candidateId(application.getUserId() != null ? application.getUserId() : (application.getUser() != null ? application.getUser().getId() : null))
                        .createdByUserId(user.getId())
                        .build());

        populateOfferFieldsFromRequest(offer, request);
        offer.setStatus(status);
        offer.setDecisionId(eligibility.getDecisionId());
        offer.setRequiresApproval(requiresApproval);
        offer.setSubmittedAt(LocalDateTime.now());
        offer.setSubmittedByUserId(user.getId());
        offer.setRequiresCompensationException(hasException);
        offer.setCompensationExceptionReason(request.getCompensationExceptionReason());

        if (!requiresApproval) {
            offer.setApprovedAt(LocalDateTime.now());
            offer.setApproverId(user.getId());
            offer.setApproverName(user.getName() != null ? user.getName() : user.getEmail());
            offer.setApprovalNotes("Auto-approved by authorized executive (" + user.getEmail() + ")");
            offer.setIsCompensationExceptionApproved(hasException);
        }

        JobOffer saved = jobOfferRepository.save(offer);

        emitOutboxEvent(EventType.JOB_OFFER_GENERATED, saved, user, companyId);

        recordAction(saved.getId(), JobOfferActionType.SUBMITTED, user, companyId,
                null, status.name(), "Offer submitted: baseSalary=" + request.getBaseSalary() + " " + request.getCurrency());

        if (hasException) {
            recordAction(saved.getId(), JobOfferActionType.EXCEPTION_REQUESTED, user, companyId,
                    null, status.name(), "Compensation exception requested: " + request.getCompensationExceptionReason());
        }

        if (!requiresApproval) {
            emitOutboxEvent(EventType.JOB_OFFER_APPROVED, saved, user, companyId);
            recordAction(saved.getId(), JobOfferActionType.APPROVED, user, companyId,
                    OfferStatus.PENDING_APPROVAL.name(), OfferStatus.APPROVED.name(), "Auto-approved by executive");
            if (hasException) {
                recordAction(saved.getId(), JobOfferActionType.EXCEPTION_APPROVED, user, companyId,
                        null, OfferStatus.APPROVED.name(), "Exception auto-approved by executive");
            }
            // Generate offer document automatically
            try {
                generateOfferDocumentInternal(saved, application, companyId);
            } catch (Exception e) {
                log.warn("Auto document generation failed for offer ID {}: {}", saved.getId(), e.getMessage());
            }
        }

        dispatchSubmissionNotification(saved, application, user, requiresApproval, request.getApproverId());
        recordAuditLog("SUBMIT_JOB_OFFER", companyId, "JOB_OFFER", saved.getId(), user,
                "Offer submitted: baseSalary=" + request.getBaseSalary() + ", requiresApproval=" + requiresApproval);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public JobOfferDto approveOffer(Long companyId, Long offerId, JobOfferApprovalRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        if (!isCompanyApprover(user, companyId)) {
            throw new UnauthorizedException("Access denied: only Company Owners or Admins can approve job offers");
        }

        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (!companyId.equals(offer.getCompanyId())) {
            throw new UnauthorizedException("Access denied: offer does not belong to specified company");
        }

        if (Boolean.TRUE.equals(offer.getIsSuperseded())) {
            throw new BadRequestException("Cannot approve a superseded job offer");
        }

        if (offer.getStatus() != OfferStatus.PENDING_APPROVAL) {
            if (offer.getStatus() == OfferStatus.APPROVED) {
                return mapToDto(offer); // Idempotent
            }
            throw new BadRequestException("Offer is not in approvable status. Current status: " + offer.getStatus());
        }

        // Separation of duties enforcement: Submitter cannot approve their own offer
        if (Boolean.TRUE.equals(offer.getRequiresApproval())
                && offer.getCreatedByUserId() != null
                && offer.getCreatedByUserId().equals(user.getId())
                && user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
            throw new BadRequestException("Separation of duties violation: Offer creator cannot approve their own offer.");
        }

        JobApplication application = jobApplicationRepository.findById(offer.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + offer.getApplicationId()));

        boolean approved = Boolean.TRUE.equals(request.getApproved());
        String prevStatus = offer.getStatus().name();

        if (approved) {
            offer.setStatus(OfferStatus.APPROVED);
            offer.setApprovedAt(LocalDateTime.now());
            offer.setApproverId(user.getId());
            offer.setApproverName(user.getName() != null ? user.getName() : user.getEmail());
            offer.setApprovalNotes(request.getApprovalNotes());
            if (Boolean.TRUE.equals(offer.getRequiresCompensationException())) {
                offer.setIsCompensationExceptionApproved(true);
            }

            JobOffer saved = jobOfferRepository.save(offer);

            emitOutboxEvent(EventType.JOB_OFFER_APPROVED, saved, user, companyId);

            recordAction(saved.getId(), JobOfferActionType.APPROVED, user, companyId,
                    prevStatus, OfferStatus.APPROVED.name(), request.getApprovalNotes());

            if (Boolean.TRUE.equals(saved.getRequiresCompensationException())) {
                recordAction(saved.getId(), JobOfferActionType.EXCEPTION_APPROVED, user, companyId,
                        prevStatus, OfferStatus.APPROVED.name(), "Compensation exception approved by " + user.getEmail());
            }

            // Generate offer document automatically on approval
            try {
                generateOfferDocumentInternal(saved, application, companyId);
            } catch (Exception e) {
                log.warn("Automatic document generation failed during offer approval: {}", e.getMessage());
            }

            dispatchApprovalNotification(saved, application, user, true);
            recordAuditLog("APPROVE_JOB_OFFER", companyId, "JOB_OFFER", offerId, user,
                    "Offer approved: notes=" + request.getApprovalNotes());

            return mapToDto(saved);
        } else {
            offer.setStatus(OfferStatus.REJECTED);
            offer.setApprovalNotes(request.getApprovalNotes());

            JobOffer saved = jobOfferRepository.save(offer);

            recordAction(saved.getId(), JobOfferActionType.REJECTED, user, companyId,
                    prevStatus, OfferStatus.REJECTED.name(), request.getApprovalNotes());

            dispatchApprovalNotification(saved, application, user, false);
            recordAuditLog("REJECT_JOB_OFFER", companyId, "JOB_OFFER", offerId, user,
                    "Offer approval rejected: notes=" + request.getApprovalNotes());

            return mapToDto(saved);
        }
    }

    @Override
    @Transactional
    public JobOfferDto rejectOffer(Long companyId, Long offerId, String reason, String username) {
        return approveOffer(companyId, offerId, JobOfferApprovalRequest.builder()
                .approved(false)
                .approvalNotes(reason != null ? reason : "Offer rejected by reviewer")
                .build(), username);
    }

    @Override
    @Transactional
    public JobOfferDto returnForRevision(Long companyId, Long offerId, String reason, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        if (!isCompanyApprover(user, companyId)) {
            throw new UnauthorizedException("Access denied: only Company Owners or Admins can return offers for revision");
        }

        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (!companyId.equals(offer.getCompanyId())) {
            throw new UnauthorizedException("Access denied: offer does not belong to specified company");
        }

        if (Boolean.TRUE.equals(offer.getIsSuperseded())) {
            throw new BadRequestException("Cannot return a superseded offer");
        }

        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("Revision instructions and feedback are required");
        }

        String prevStatus = offer.getStatus() != null ? offer.getStatus().name() : "UNKNOWN";

        offer.setStatus(OfferStatus.RETURNED_FOR_REVISION);
        offer.setApprovalNotes(reason);

        JobOffer saved = jobOfferRepository.save(offer);

        emitOutboxEvent(EventType.JOB_OFFER_REVISION_REQUESTED, saved, user, companyId);

        recordAction(saved.getId(), JobOfferActionType.RETURNED_FOR_REVISION, user, companyId,
                prevStatus, OfferStatus.RETURNED_FOR_REVISION.name(), reason);

        JobApplication application = jobApplicationRepository.findById(offer.getApplicationId()).orElse(null);
        if (application != null) {
            dispatchApprovalNotification(saved, application, user, false);
        }

        recordAuditLog("RETURN_JOB_OFFER", companyId, "JOB_OFFER", offerId, user,
                "Offer returned for revision: reason=" + reason);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public JobOfferDto supersedeOffer(Long companyId, Long offerId, JobOfferCreateRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobOffer oldOffer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (!companyId.equals(oldOffer.getCompanyId())) {
            throw new UnauthorizedException("Access denied: offer does not belong to specified company");
        }

        if (Boolean.TRUE.equals(oldOffer.getIsSuperseded())) {
            throw new BadRequestException("Offer ID #" + offerId + " is already superseded.");
        }

        JobApplication application = jobApplicationRepository.findById(oldOffer.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + oldOffer.getApplicationId()));

        if (application.getStatus().isTerminal()) {
            throw new BadRequestException("Application is in terminal state " + application.getStatus() + " and cannot be revised.");
        }

        CompensationValidationResult compVal = compensationRulesEngine.validateCompensation(
                application.getJobId(),
                request.getBaseSalary(),
                request.getCurrency(),
                request.getPayPeriod(),
                request.getVariableCompensation(),
                request.getSignOnBonus()
        );

        boolean approver = isCompanyApprover(user, companyId);
        boolean hasException = Boolean.TRUE.equals(compVal.getRequiresCompensationException());
        boolean requiresApproval = Boolean.TRUE.equals(request.getRequiresApproval()) || !approver || hasException;
        OfferStatus status = requiresApproval ? OfferStatus.PENDING_APPROVAL : OfferStatus.APPROVED;

        JobOffer newOffer = JobOffer.builder()
                .applicationId(application.getId())
                .jobId(application.getJobId())
                .companyId(companyId)
                .candidateId(application.getUserId() != null ? application.getUserId() : (application.getUser() != null ? application.getUser().getId() : null))
                .decisionId(oldOffer.getDecisionId())
                .createdByUserId(user.getId())
                .supersededOfferId(oldOffer.getId())
                .isSuperseded(false)
                .requiresApproval(requiresApproval)
                .requiresCompensationException(hasException)
                .compensationExceptionReason(request.getCompensationExceptionReason())
                .status(status)
                .submittedAt(LocalDateTime.now())
                .submittedByUserId(user.getId())
                .build();

        populateOfferFieldsFromRequest(newOffer, request);

        if (!requiresApproval) {
            newOffer.setApprovedAt(LocalDateTime.now());
            newOffer.setApproverId(user.getId());
            newOffer.setApproverName(user.getName() != null ? user.getName() : user.getEmail());
            newOffer.setIsCompensationExceptionApproved(hasException);
        }

        JobOffer savedNew = jobOfferRepository.save(newOffer);

        emitOutboxEvent(EventType.JOB_OFFER_GENERATED, savedNew, user, companyId);
        if (!requiresApproval) {
            emitOutboxEvent(EventType.JOB_OFFER_APPROVED, savedNew, user, companyId);
        }

        // Mark old offer superseded
        oldOffer.setIsSuperseded(true);
        oldOffer.setSupersededById(savedNew.getId());
        oldOffer.setStatus(OfferStatus.SUPERSEDED);
        jobOfferRepository.save(oldOffer);

        recordAction(oldOffer.getId(), JobOfferActionType.SUPERSEDED, user, companyId,
                oldOffer.getStatus().name(), OfferStatus.SUPERSEDED.name(),
                "Superseded by revised offer ID #" + savedNew.getId());

        recordAction(savedNew.getId(), JobOfferActionType.SUBMITTED, user, companyId,
                null, status.name(), "Replacement offer submitted; replaces ID #" + oldOffer.getId());

        if (!requiresApproval) {
            recordAction(savedNew.getId(), JobOfferActionType.APPROVED, user, companyId,
                    OfferStatus.PENDING_APPROVAL.name(), OfferStatus.APPROVED.name(), "Auto-approved by executive");
            try {
                generateOfferDocumentInternal(savedNew, application, companyId);
            } catch (Exception e) {
                log.warn("Document generation failed during offer supersession: {}", e.getMessage());
            }
        }

        log.info("Superseded job offer ID {} with new offer ID {} by {}", oldOffer.getId(), savedNew.getId(), user.getEmail());
        return mapToDto(savedNew);
    }

    @Override
    @Transactional
    public JobOfferDto generateOfferDocument(Long companyId, Long offerId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        if (!companyId.equals(offer.getCompanyId())) {
            throw new UnauthorizedException("Access denied: offer does not belong to specified company");
        }

        JobApplication application = jobApplicationRepository.findById(offer.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + offer.getApplicationId()));

        ApplicationDocument doc = generateOfferDocumentInternal(offer, application, companyId);
        offer.setOfferLetterDocumentId(doc.getId());
        JobOffer saved = jobOfferRepository.save(offer);

        recordAction(saved.getId(), JobOfferActionType.DOCUMENT_GENERATED, user, companyId,
                saved.getStatus().name(), saved.getStatus().name(), "Generated offer document ID #" + doc.getId());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadOfferDocument(Long companyId, Long offerId, String username) {
        User user = userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist"));

        JobOffer offer = jobOfferRepository.findById(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        // Candidates can download their own offer document
        if (user.getRole() == Role.USER) {
            if (!user.getId().equals(offer.getCandidateId())) {
                throw new UnauthorizedException("Access denied: candidate cannot view another user's offer document");
            }
        } else {
            companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");
            if (!companyId.equals(offer.getCompanyId())) {
                throw new UnauthorizedException("Access denied: offer does not belong to specified company");
            }
        }

        if (offer.getOfferLetterDocumentId() == null) {
            throw new ResourceNotFoundException("No offer letter document has been generated for offer ID: " + offerId);
        }

        ApplicationDocument doc = applicationDocumentRepository.findById(offer.getOfferLetterDocumentId())
                .orElseThrow(() -> new ResourceNotFoundException("Offer letter document not found"));

        return profileDocumentStorageService.retrieveDocument(doc.getStorageReference());
    }

    @Override
    @Transactional(readOnly = true)
    public JobOfferDto getOfferById(Long companyId, Long offerId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        return mapToDto(offer);
    }

    @Override
    @Transactional(readOnly = true)
    public JobOfferDto getActiveOfferByApplication(Long companyId, Long applicationId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        JobOffer offer = jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("No active offer found for application ID: " + applicationId));

        return mapToDto(offer);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobOfferActionDto> getOfferHistory(Long companyId, Long offerId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        List<JobOfferAction> actions = jobOfferActionRepository.findByOfferIdOrderByCreatedAtAsc(offer.getId());
        return actions.stream().map(this::mapActionToDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobOfferDto> getOffers(Long companyId, OfferStatus status, Pageable pageable, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        Page<JobOffer> page;
        if (status != null) {
            page = jobOfferRepository.findByCompanyIdAndStatusAndIsSupersededFalse(companyId, status, pageable);
        } else {
            page = jobOfferRepository.findByCompanyIdAndIsSupersededFalse(companyId, pageable);
        }

        return PageResponse.of(page.map(this::mapToDto));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobOfferDto> getPendingApprovals(Long companyId, Pageable pageable, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        Page<JobOffer> page = jobOfferRepository.findByCompanyIdAndStatusAndIsSupersededFalse(companyId, OfferStatus.PENDING_APPROVAL, pageable);
        return PageResponse.of(page.map(this::mapToDto));
    }

    @Override
    @Transactional(readOnly = true)
    public OfferDeliveryEligibilityResponse getDeliveryEligibility(Long companyId, Long offerId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobOffer offer = jobOfferRepository.findByIdAndCompanyId(offerId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + offerId));

        List<String> blockers = new ArrayList<>();

        if (offer.getStatus() != OfferStatus.APPROVED) {
            blockers.add("Offer status is '" + offer.getStatus() + "'; must be APPROVED to deliver to candidate.");
        }
        if (offer.isExpired()) {
            blockers.add("Offer has expired on " + offer.getExpirationDate() + ".");
        }
        if (Boolean.TRUE.equals(offer.getIsSuperseded())) {
            blockers.add("Offer is superseded by a newer revision.");
        }
        if (offer.getOfferLetterDocumentId() == null) {
            blockers.add("Offer letter document has not been generated.");
        }
        if (Boolean.TRUE.equals(offer.getRequiresCompensationException())
                && !Boolean.TRUE.equals(offer.getIsCompensationExceptionApproved())) {
            blockers.add("Compensation exception is pending approval.");
        }

        JobApplication application = jobApplicationRepository.findById(offer.getApplicationId()).orElse(null);
        if (application == null || application.getStatus() != ApplicationStatus.OFFER) {
            blockers.add("Application is not in 'OFFER' stage.");
        }

        boolean eligible = blockers.isEmpty();

        return OfferDeliveryEligibilityResponse.builder()
                .offerId(offer.getId())
                .applicationId(offer.getApplicationId())
                .jobId(offer.getJobId())
                .candidateId(offer.getCandidateId())
                .status(offer.getStatus())
                .isEligibleForDelivery(eligible)
                .baseSalary(offer.getBaseSalary())
                .currency(offer.getCurrency())
                .expirationDate(offer.getExpirationDate())
                .offerLetterDocumentId(offer.getOfferLetterDocumentId())
                .approvedAt(offer.getApprovedAt())
                .approverName(offer.getApproverName())
                .ineligibilityReasons(blockers)
                .build();
    }

    // ─── PRIVATE HELPERS ───

    private OfferEligibilityResponse validateOfferEligibility(Long companyId, Long applicationId, String username) {
        OfferEligibilityResponse eligibility = hiringDecisionEngine.getOfferEligibility(companyId, applicationId, username);
        if (!Boolean.TRUE.equals(eligibility.getIsEligibleForOffer())) {
            throw new BadRequestException("Application is not eligible for offer creation: " +
                    String.join("; ", eligibility.getIneligibilityReasons()));
        }
        return eligibility;
    }

    private void populateOfferFieldsFromRequest(JobOffer offer, JobOfferCreateRequest request) {
        offer.setBaseSalary(request.getBaseSalary());
        offer.setCurrency(request.getCurrency() != null ? request.getCurrency().trim().toUpperCase() : "USD");
        offer.setPayPeriod(request.getPayPeriod() != null ? request.getPayPeriod().trim().toUpperCase() : "ANNUAL");
        offer.setVariableCompensation(request.getVariableCompensation() != null ? request.getVariableCompensation() : BigDecimal.ZERO);
        offer.setSignOnBonus(request.getSignOnBonus() != null ? request.getSignOnBonus() : BigDecimal.ZERO);
        offer.setEquityGrantDetails(request.getEquityGrantDetails());
        offer.setBenefitsSummary(request.getBenefitsSummary());
        offer.setSpecialConditions(request.getSpecialConditions());
        offer.setProposedStartDate(request.getProposedStartDate());
        offer.setEmploymentType(request.getEmploymentType() != null ? request.getEmploymentType() : "FULL_TIME");

        int expDays = request.getExpirationDays() != null ? request.getExpirationDays() : 7;
        offer.setExpirationDate(LocalDateTime.now().plusDays(expDays));
    }

    private ApplicationDocument generateOfferDocumentInternal(JobOffer offer, JobApplication application, Long companyId) {
        Company company = companyRepository.findById(companyId).orElse(null);
        JobPosting job = jobPostingRepository.findById(application.getJobId()).orElse(null);

        String candidateName = application.getCandidateNameSnapshot() != null ? application.getCandidateNameSnapshot() :
                (application.getUser() != null ? application.getUser().getName() : "Candidate");
        String candidateEmail = application.getCandidateEmailSnapshot() != null ? application.getCandidateEmailSnapshot() :
                (application.getUser() != null ? application.getUser().getEmail() : "");
        String jobTitle = job != null ? job.getTitle() : "Software Engineer";
        String companyName = company != null ? company.getName() : "HirrApp Partner Company";

        byte[] pdfBytes = offerLetterPdfGenerator.generateOfferPdf(offer, candidateName, candidateEmail, jobTitle, companyName);

        String checksum = computeSha256(pdfBytes);
        String filename = "Offer_Letter_App_" + application.getId() + "_Offer_" + (offer.getId() != null ? offer.getId() : "draft") + ".pdf";

        String storageRef = profileDocumentStorageService.storeDocument(offer.getCandidateId(), filename, pdfBytes);

        ApplicationDocument doc = ApplicationDocument.builder()
                .applicationId(application.getId())
                .companyId(companyId)
                .candidateId(offer.getCandidateId())
                .documentCategory(RecruitmentDocumentCategory.OFFER_DOCUMENT)
                .originalFilename(filename)
                .storageReference(storageRef)
                .mimeType("application/pdf")
                .fileSize((long) pdfBytes.length)
                .fileChecksum(checksum)
                .verificationStatus(DocumentVerificationStatus.VERIFIED)
                .verifiedAt(LocalDateTime.now())
                .verifiedByUserId(offer.getCreatedByUserId())
                .build();

        ApplicationDocument savedDoc = applicationDocumentRepository.save(doc);
        offer.setOfferLetterDocumentId(savedDoc.getId());
        jobOfferRepository.save(offer);

        return savedDoc;
    }

    private String computeSha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(data));
        } catch (Exception e) {
            return null;
        }
    }

    private void recordAction(Long offerId, JobOfferActionType actionType, User actor,
                              Long companyId, String prevStatus, String newStatus, String notes) {
        try {
            JobOfferAction action = JobOfferAction.builder()
                    .offerId(offerId)
                    .actionType(actionType)
                    .actorId(actor.getId())
                    .actorName(actor.getName() != null ? actor.getName() : actor.getEmail())
                    .actorEmail(actor.getEmail())
                    .actorRole(resolveActorRoleName(actor, companyId))
                    .previousStatus(prevStatus)
                    .newStatus(newStatus)
                    .notes(notes)
                    .build();
            jobOfferActionRepository.save(action);
        } catch (Exception e) {
            log.warn("Failed to record job offer action: {}", e.getMessage());
        }
    }

    private void dispatchSubmissionNotification(JobOffer offer, JobApplication application,
                                                User user, boolean requiresApproval, Long approverId) {
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();
        if (notificationService == null) return;

        try {
            if (requiresApproval && approverId != null) {
                notificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(approverId)
                        .type(NotificationType.GENERAL)
                        .title("Job Offer Approval Required")
                        .message("An offer for application #" + application.getId() + " was submitted by " + user.getEmail() + " requiring your sign-off.")
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(application.getId())
                        .build());
            }
        } catch (Exception e) {
            log.warn("Failed to dispatch job offer submission notification: {}", e.getMessage());
        }
    }

    private void dispatchApprovalNotification(JobOffer offer, JobApplication application, User approver, boolean approved) {
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();
        if (notificationService == null || offer.getCreatedByUserId() == null) return;

        try {
            notificationService.createNotification(CreateNotificationCommand.builder()
                    .userId(offer.getCreatedByUserId())
                    .type(NotificationType.GENERAL)
                    .title("Job Offer " + (approved ? "Approved" : "Rejected/Returned"))
                    .message("Your job offer for application #" + application.getId() + " was " +
                            (approved ? "approved by " : "rejected/returned by ") + approver.getEmail())
                    .relatedResourceType(RelatedResourceType.APPLICATION)
                    .relatedResourceId(application.getId())
                    .build());
        } catch (Exception e) {
            log.warn("Failed to dispatch offer approval notification: {}", e.getMessage());
        }
    }

    private void recordAuditLog(String action, Long companyId, String targetType, Long targetId, User actor, String details) {
        SuperAdminAuditLogRepository auditRepo = auditLogRepositoryProvider.getIfAvailable();
        if (auditRepo != null) {
            try {
                SuperAdminAuditLog audit = SuperAdminAuditLog.builder()
                        .action(action)
                        .category(AuditCategory.APPLICATION_LIFECYCLE.name())
                        .severity(AuditSeverity.INFO)
                        .actorEmail(actor.getEmail())
                        .actorId(actor.getId())
                        .tenantId(companyId)
                        .targetId(targetId)
                        .details(details)
                        .build();
                auditRepo.save(audit);
            } catch (Exception e) {
                log.warn("Failed to persist recruitment audit log: {}", e.getMessage());
            }
        }
    }

    private JobOfferDto mapToDto(JobOffer o) {
        BigDecimal totalTargetCash = (o.getBaseSalary() != null ? o.getBaseSalary() : BigDecimal.ZERO)
                .add(o.getVariableCompensation() != null ? o.getVariableCompensation() : BigDecimal.ZERO)
                .add(o.getSignOnBonus() != null ? o.getSignOnBonus() : BigDecimal.ZERO);

        return JobOfferDto.builder()
                .id(o.getId())
                .applicationId(o.getApplicationId())
                .jobId(o.getJobId())
                .companyId(o.getCompanyId())
                .candidateId(o.getCandidateId())
                .decisionId(o.getDecisionId())
                .status(o.getStatus())
                .baseSalary(o.getBaseSalary())
                .currency(o.getCurrency())
                .payPeriod(o.getPayPeriod())
                .variableCompensation(o.getVariableCompensation())
                .signOnBonus(o.getSignOnBonus())
                .totalTargetCash(totalTargetCash)
                .equityGrantDetails(o.getEquityGrantDetails())
                .benefitsSummary(o.getBenefitsSummary())
                .specialConditions(o.getSpecialConditions())
                .proposedStartDate(o.getProposedStartDate())
                .employmentType(o.getEmploymentType())
                .offerLetterDocumentId(o.getOfferLetterDocumentId())
                .extendedAt(o.getExtendedAt())
                .expirationDate(o.getExpirationDate())
                .decisionDate(o.getDecisionDate())
                .candidateViewedAt(o.getCandidateViewedAt())
                .candidateViewCount(o.getCandidateViewCount())
                .acceptedAt(o.getAcceptedAt())
                .declineReason(o.getDeclineReason())
                .withdrawnAt(o.getWithdrawnAt())
                .withdrawnReason(o.getWithdrawnReason())
                .extensionReason(o.getExtensionReason())
                .requiresApproval(o.getRequiresApproval())
                .approverId(o.getApproverId())
                .approverName(o.getApproverName())
                .approvalNotes(o.getApprovalNotes())
                .approvedAt(o.getApprovedAt())
                .requiresCompensationException(o.getRequiresCompensationException())
                .compensationExceptionReason(o.getCompensationExceptionReason())
                .isCompensationExceptionApproved(o.getIsCompensationExceptionApproved())
                .isSuperseded(o.getIsSuperseded())
                .supersededById(o.getSupersededById())
                .supersededOfferId(o.getSupersededOfferId())
                .createdByUserId(o.getCreatedByUserId())
                .submittedAt(o.getSubmittedAt())
                .version(o.getVersion())
                .createdAt(o.getCreatedAt())
                .updatedAt(o.getUpdatedAt())
                .build();
    }

    private JobOfferActionDto mapActionToDto(JobOfferAction a) {
        return JobOfferActionDto.builder()
                .id(a.getId())
                .offerId(a.getOfferId())
                .actionType(a.getActionType())
                .actorId(a.getActorId())
                .actorName(a.getActorName())
                .actorEmail(a.getActorEmail())
                .actorRole(a.getActorRole())
                .previousStatus(a.getPreviousStatus())
                .newStatus(a.getNewStatus())
                .notes(a.getNotes())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private void emitOutboxEvent(EventType eventType, JobOffer offer, User actor, Long companyId) {
        TransactionalOutboxService outboxService = transactionalOutboxServiceProvider != null
                ? transactionalOutboxServiceProvider.getIfAvailable() : null;
        if (outboxService == null || offer == null) {
            return;
        }
        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("offerId", offer.getId());
        payload.put("applicationId", offer.getApplicationId());
        payload.put("companyId", companyId);
        payload.put("candidateUserId", offer.getCandidateId());
        payload.put("offerStatus", offer.getStatus() != null ? offer.getStatus().name() : null);
        payload.put("offerVersion", offer.getVersion());
        payload.put("currency", offer.getCurrency());
        payload.put("expiryDate", offer.getExpirationDate() != null ? offer.getExpirationDate().toString() : null);
        payload.put("actorUserId", actor != null ? actor.getId() : null);
        payload.put("occurredAt", LocalDateTime.now().toString());

        outboxService.recordEvent(
                eventType,
                "JOB_OFFER",
                offer.getId(),
                actor != null ? actor.getId() : null,
                String.valueOf(companyId),
                java.util.UUID.randomUUID().toString(),
                payload
        );
    }
}

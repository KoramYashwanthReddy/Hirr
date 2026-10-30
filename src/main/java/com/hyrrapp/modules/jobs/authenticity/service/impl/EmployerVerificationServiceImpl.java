package com.hyrrapp.modules.jobs.authenticity.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.authenticity.dto.EmployerVerificationResponseDto;
import com.hyrrapp.modules.jobs.authenticity.dto.EmployerVerificationSubmissionDto;
import com.hyrrapp.modules.jobs.authenticity.entity.EmployerVerificationRequest;
import com.hyrrapp.modules.jobs.authenticity.enums.EmployerVerificationStatus;
import com.hyrrapp.modules.jobs.authenticity.repository.EmployerVerificationRequestRepository;
import com.hyrrapp.modules.jobs.authenticity.service.EmployerVerificationService;
import com.hyrrapp.modules.jobs.service.IndividualPosterEligibilityService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.Optional;

@Slf4j
@Service
public class EmployerVerificationServiceImpl implements EmployerVerificationService {

    private final EmployerVerificationRequestRepository verificationRequestRepository;
    private final CompanyRepository companyRepository;
    private final Optional<IndividualPosterEligibilityService> individualPosterEligibilityService;
    private final Optional<NotificationService> notificationService;
    private final Optional<SuperAdminAuditLogService> auditLogService;
    private final Optional<UserRepository> userRepository;

    @Autowired
    public EmployerVerificationServiceImpl(
            EmployerVerificationRequestRepository verificationRequestRepository,
            CompanyRepository companyRepository,
            Optional<IndividualPosterEligibilityService> individualPosterEligibilityService,
            Optional<NotificationService> notificationService,
            Optional<SuperAdminAuditLogService> auditLogService,
            Optional<UserRepository> userRepository) {
        this.verificationRequestRepository = verificationRequestRepository;
        this.companyRepository = companyRepository;
        this.individualPosterEligibilityService = individualPosterEligibilityService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.userRepository = userRepository;
    }

    public EmployerVerificationServiceImpl(
            EmployerVerificationRequestRepository verificationRequestRepository,
            CompanyRepository companyRepository,
            Optional<IndividualPosterEligibilityService> individualPosterEligibilityService,
            Optional<NotificationService> notificationService,
            Optional<SuperAdminAuditLogService> auditLogService) {
        this(verificationRequestRepository, companyRepository, individualPosterEligibilityService, notificationService, auditLogService, Optional.empty());
    }

    @Override
    @Transactional
    public EmployerVerificationResponseDto submitVerification(Long companyId, Long userId, EmployerVerificationSubmissionDto submission) {
        if (companyId == null && userId == null) {
            throw new BadRequestException("Either companyId or userId must be provided for verification submission");
        }
        if (submission == null) {
            throw new BadRequestException("Verification submission payload is mandatory");
        }

        // Validate safe document extensions (no executables or shell scripts)
        if (submission.getDocumentUrl() != null) {
            String docLower = submission.getDocumentUrl().toLowerCase().trim();
            if (docLower.endsWith(".exe") || docLower.endsWith(".sh") || docLower.endsWith(".bat") ||
                docLower.endsWith(".cmd") || docLower.endsWith(".msi") || docLower.endsWith(".vbs") ||
                docLower.contains("../") || docLower.contains("..\\")) {
                throw new BadRequestException("Unsupported or unsafe document file format");
            }
        }

        Long effectiveCompanyId = (submission.getCompanyId() != null) ? submission.getCompanyId() : companyId;

        EmployerVerificationRequest request = EmployerVerificationRequest.builder()
                .companyId(effectiveCompanyId)
                .userId(userId)
                .companyName(submission.getCompanyName().trim())
                .businessRegistrationNumber(submission.getBusinessRegistrationNumber().trim())
                .officialWebsite(submission.getOfficialWebsite() != null ? submission.getOfficialWebsite().trim() : null)
                .officialEmail(submission.getOfficialEmail().trim().toLowerCase())
                .contactPhone(submission.getContactPhone() != null ? submission.getContactPhone().trim() : null)
                .documentUrl(submission.getDocumentUrl() != null ? submission.getDocumentUrl().trim() : null)
                .documentType(submission.getDocumentType() != null ? submission.getDocumentType().trim() : "BUSINESS_REGISTRATION")
                .status(EmployerVerificationStatus.PENDING_REVIEW)
                .build();

        EmployerVerificationRequest saved = verificationRequestRepository.save(request);

        // Update company state if applicable
        if (effectiveCompanyId != null) {
            companyRepository.findById(effectiveCompanyId).ifPresent(company -> {
                if (!"VERIFIED".equalsIgnoreCase(company.getVerification())) {
                    company.setVerification("PENDING");
                    companyRepository.save(company);
                }
            });
        }

        log.info("Employer verification request submitted for companyId={}, userId={}", effectiveCompanyId, userId);

        auditSafe("EMPLOYER_VERIFICATION_SUBMITTED",
                "Verification submitted for " + submission.getCompanyName() + " (Doc: " + submission.getDocumentType() + ")",
                effectiveCompanyId != null ? "COMPANY" : "USER",
                effectiveCompanyId != null ? effectiveCompanyId : userId,
                submission.getOfficialEmail());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EmployerVerificationResponseDto getVerificationStatus(Long companyId, Long userId) {
        Optional<EmployerVerificationRequest> latestReq = Optional.empty();
        if (companyId != null) {
            latestReq = verificationRequestRepository.findTopByCompanyIdOrderByCreatedAtDesc(companyId);
        }
        if (latestReq.isEmpty() && userId != null) {
            latestReq = verificationRequestRepository.findTopByUserIdOrderByCreatedAtDesc(userId);
        }

        if (latestReq.isPresent()) {
            return mapToDto(latestReq.get());
        }

        // Fallback to checking Company entity directly
        if (companyId != null) {
            Optional<Company> companyOpt = companyRepository.findById(companyId);
            if (companyOpt.isPresent()) {
                Company c = companyOpt.get();
                EmployerVerificationStatus status = "VERIFIED".equalsIgnoreCase(c.getVerification())
                        ? EmployerVerificationStatus.VERIFIED
                        : ("PENDING".equalsIgnoreCase(c.getVerification())
                        ? EmployerVerificationStatus.PENDING_REVIEW
                        : EmployerVerificationStatus.NOT_SUBMITTED);

                return EmployerVerificationResponseDto.builder()
                        .companyId(c.getId())
                        .companyName(c.getName())
                        .officialWebsite(c.getWebsite())
                        .officialEmail(c.getEmail())
                        .contactPhone(c.getPhone())
                        .status(status)
                        .createdAt(c.getCreatedAt())
                        .build();
            }
        }

        return EmployerVerificationResponseDto.builder()
                .companyId(companyId)
                .userId(userId)
                .status(EmployerVerificationStatus.NOT_SUBMITTED)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmployerVerificationResponseDto> getVerificationQueue(EmployerVerificationStatus status, String query, Pageable pageable) {
        Page<EmployerVerificationRequest> page = verificationRequestRepository.findFiltered(status, query, pageable);
        return PageResponse.<EmployerVerificationResponseDto>builder()
                .content(page.getContent().stream().map(this::mapToDto).toList())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional
    public EmployerVerificationResponseDto reviewVerification(Long requestId, EmployerVerificationStatus decision, String notes, String reviewerEmail) {
        if (requestId == null) {
            throw new BadRequestException("Request ID must not be null");
        }
        if (decision == null) {
            throw new BadRequestException("Decision status must not be null");
        }

        EmployerVerificationRequest request = verificationRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("EmployerVerificationRequest not found with id: " + requestId));

        // Separation of Duties: Submitter / Employer owner cannot approve their own verification request
        if (reviewerEmail != null) {
            if (request.getOfficialEmail() != null && reviewerEmail.trim().equalsIgnoreCase(request.getOfficialEmail().trim())) {
                throw new BadRequestException("Separation of duties violation: Submitter cannot approve their own employer verification request");
            }
            if (userRepository.isPresent() && request.getUserId() != null) {
                userRepository.get().findByEmail(reviewerEmail.trim()).ifPresent(revUser -> {
                    if (revUser.getId() != null && revUser.getId().equals(request.getUserId())) {
                        throw new BadRequestException("Separation of duties violation: Submitter cannot approve their own employer verification request");
                    }
                });
            }
        }

        request.setStatus(decision);
        request.setReviewedBy(reviewerEmail != null ? reviewerEmail : "moderator");
        request.setReviewNotes(notes);
        request.setReviewedAt(LocalDateTime.now());

        EmployerVerificationRequest saved = verificationRequestRepository.save(request);

        // Update corresponding company
        if (request.getCompanyId() != null) {
            companyRepository.findById(request.getCompanyId()).ifPresent(company -> {
                if (decision == EmployerVerificationStatus.VERIFIED) {
                    company.setVerification("VERIFIED");
                } else if (decision == EmployerVerificationStatus.REJECTED) {
                    company.setVerification("REJECTED");
                } else if (decision == EmployerVerificationStatus.SUSPENDED) {
                    company.setVerification("UNVERIFIED");
                }
                companyRepository.save(company);
            });
        }

        // Notify poster / employer
        notifyPoster(saved, decision, notes);

        auditSafe("EMPLOYER_VERIFICATION_REVIEWED",
                "Verification review decision " + decision + " by " + reviewerEmail + ": " + (notes != null ? notes : "No notes"),
                request.getCompanyId() != null ? "COMPANY" : "USER",
                request.getCompanyId() != null ? request.getCompanyId() : request.getUserId(),
                reviewerEmail);

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEmployerVerified(Long companyId, Long userId) {
        if (companyId != null) {
            Optional<Company> companyOpt = companyRepository.findById(companyId);
            if (companyOpt.isPresent() && "VERIFIED".equalsIgnoreCase(companyOpt.get().getVerification())) {
                return true;
            }
            Optional<EmployerVerificationRequest> req = verificationRequestRepository.findTopByCompanyIdOrderByCreatedAtDesc(companyId);
            return req.isPresent() && req.get().getStatus() == EmployerVerificationStatus.VERIFIED;
        }

        if (userId != null) {
            if (individualPosterEligibilityService.isPresent() &&
                individualPosterEligibilityService.get().isEligibleToPublish(userId)) {
                return true;
            }
            Optional<EmployerVerificationRequest> req = verificationRequestRepository.findTopByUserIdOrderByCreatedAtDesc(userId);
            return req.isPresent() && req.get().getStatus() == EmployerVerificationStatus.VERIFIED;
        }

        return false;
    }

    private void notifyPoster(EmployerVerificationRequest request, EmployerVerificationStatus decision, String notes) {
        if (notificationService.isEmpty() || request.getUserId() == null) {
            return;
        }
        try {
            String title = "Employer Verification Update: " + decision.name();
            String message = "Your verification request for " + request.getCompanyName() + " has been updated to: " + decision.name() +
                             (notes != null && !notes.isBlank() ? ". Notes: " + notes : ".");

            notificationService.get().createNotification(CreateNotificationCommand.builder()
                    .userId(request.getUserId())
                    .type(NotificationType.VERIFICATION_STATUS_CHANGED)
                    .title(title)
                    .message(message)
                    .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                    .relatedResourceId(request.getId())
                    .idempotencyKey("verif-decision-" + request.getId() + "-" + decision.name())
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to deliver verification notification: {}", ex.getMessage());
        }
    }

    private void auditSafe(String action, String details, String targetType, Long targetId, String actorEmail) {
        if (auditLogService.isEmpty()) return;
        try {
            auditLogService.get().logAction(
                    null,
                    actorEmail,
                    targetId,
                    null,
                    action,
                    details,
                    targetType,
                    AuditSeverity.MEDIUM,
                    "SUCCESS",
                    null,
                    "{\"targetId\":" + targetId + ",\"action\":\"" + action + "\"}"
            );
        } catch (Exception ex) {
            log.warn("Failed to audit employer verification: {}", ex.getMessage());
        }
    }

    private EmployerVerificationResponseDto mapToDto(EmployerVerificationRequest r) {
        return EmployerVerificationResponseDto.builder()
                .id(r.getId())
                .companyId(r.getCompanyId())
                .userId(r.getUserId())
                .companyName(r.getCompanyName())
                .businessRegistrationNumber(r.getBusinessRegistrationNumber())
                .officialWebsite(r.getOfficialWebsite())
                .officialEmail(r.getOfficialEmail())
                .contactPhone(r.getContactPhone())
                .documentUrl(r.getDocumentUrl())
                .documentType(r.getDocumentType())
                .status(r.getStatus())
                .reviewedBy(r.getReviewedBy())
                .reviewNotes(r.getReviewNotes())
                .reviewedAt(r.getReviewedAt())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }
}

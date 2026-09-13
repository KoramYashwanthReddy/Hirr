package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationEvent;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.company.repository.VerificationEventRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyVerificationEngine {

    private final CompanyVerificationRepository verificationRepository;
    private final VerificationEventRepository eventRepository;
    private final SuperAdminAuditLogService auditLogService;

    @Transactional
    public CompanyVerification transitionState(CompanyVerification verification, VerificationStatus newStatus, String actorEmail, String notes) {
        VerificationStatus oldStatus = verification.getStatus();

        if (oldStatus == newStatus) {
            log.info("CompanyVerification {} already in status {}", verification.getId(), newStatus);
            return verification;
        }

        validateTransition(oldStatus, newStatus);

        verification.setStatus(newStatus);
        CompanyVerification updated = verificationRepository.save(verification);

        // Record immutable verification event log
        VerificationEvent event = VerificationEvent.builder()
                .company(verification.getCompany())
                .fromStatus(oldStatus)
                .toStatus(newStatus)
                .actorEmail(actorEmail != null ? actorEmail : "system@hyrrapp.com")
                .notes(notes)
                .build();
        eventRepository.save(event);

        // Record platform audit log
        auditLogService.logAction(
                null,
                actorEmail != null ? actorEmail : "system@hyrrapp.com",
                verification.getCompany().getId(),
                verification.getCompany().getEmail(),
                "VERIFICATION_STATUS_CHANGED",
                "Company '" + verification.getCompany().getName() + "' status changed from " + oldStatus + " to " + newStatus + ". Reason/Notes: " + (notes != null ? notes : "N/A")
        );

        log.info("Company ID {} verification status transitioned: {} -> {}", verification.getCompany().getId(), oldStatus, newStatus);
        return updated;
    }

    private void validateTransition(VerificationStatus current, VerificationStatus target) {
        // Enforce valid explicit state machine transitions
        boolean valid = switch (current) {
            case DRAFT -> Set.of(VerificationStatus.SUBMITTED, VerificationStatus.EMAIL_PENDING, VerificationStatus.VERIFICATION_PENDING).contains(target);
            case SUBMITTED -> Set.of(VerificationStatus.EMAIL_PENDING, VerificationStatus.VERIFICATION_PENDING, VerificationStatus.UNDER_REVIEW, VerificationStatus.APPROVED).contains(target);
            case EMAIL_PENDING -> Set.of(VerificationStatus.VERIFICATION_PENDING, VerificationStatus.UNDER_REVIEW, VerificationStatus.APPROVED).contains(target);
            case VERIFICATION_PENDING -> Set.of(VerificationStatus.UNDER_REVIEW, VerificationStatus.APPROVED, VerificationStatus.REJECTED).contains(target);
            case UNDER_REVIEW -> Set.of(VerificationStatus.APPROVED, VerificationStatus.REJECTED, VerificationStatus.ADDITIONAL_INFO_REQUIRED, VerificationStatus.SUSPENDED).contains(target);
            case ADDITIONAL_INFO_REQUIRED -> Set.of(VerificationStatus.SUBMITTED, VerificationStatus.UNDER_REVIEW, VerificationStatus.REJECTED).contains(target);
            case APPROVED -> Set.of(VerificationStatus.SUSPENDED, VerificationStatus.UNDER_REVIEW).contains(target);
            case SUSPENDED -> Set.of(VerificationStatus.APPROVED).contains(target);
            case REJECTED -> false; // Strict requirement: Cannot directly change REJECTED to APPROVED without a fresh submission flow
        };

        if (!valid) {
            throw new BadRequestException("Illegal verification state transition from " + current + " to " + target);
        }
    }
}

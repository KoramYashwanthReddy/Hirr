package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.CompanyVerificationResponse;
import com.hyrrapp.modules.company.dto.SuperAdminReviewActionRequest;
import com.hyrrapp.modules.company.entity.CompanyOnboarding;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyOnboardingRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.VerificationEventResponse;
import com.hyrrapp.modules.company.entity.RiskLevel;
import com.hyrrapp.modules.company.repository.VerificationEventRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.stream.Collectors;

import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyApprovalService {

    private final CompanyVerificationRepository verificationRepository;
    private final VerificationEventRepository verificationEventRepository;
    private final CompanyRepository companyRepository;
    private final CompanyOnboardingRepository onboardingRepository;
    private final UserRepository userRepository;
    private final CompanyVerificationEngine verificationEngine;
    private final SuperAdminAuditLogService auditLogService;
    private final EmailCommunicationService emailService;
    private final com.hyrrapp.modules.company.repository.CompanyMemberRepository memberRepository;

    @Transactional(readOnly = true)
    public PageResponse<CompanyVerificationResponse> getVerifications(String query, String statusStr, String riskLevelStr, Pageable pageable) {
        VerificationStatus status = null;
        if (statusStr != null && !statusStr.isBlank() && !"ALL".equalsIgnoreCase(statusStr)) {
            try { status = VerificationStatus.valueOf(statusStr.toUpperCase().trim()); } catch (Exception ignored) {}
        }

        RiskLevel riskLevel = null;
        if (riskLevelStr != null && !riskLevelStr.isBlank() && !"ALL".equalsIgnoreCase(riskLevelStr)) {
            try { riskLevel = RiskLevel.valueOf(riskLevelStr.toUpperCase().trim()); } catch (Exception ignored) {}
        }

        Page<CompanyVerification> page = verificationRepository.searchVerifications(query, status, riskLevel, pageable);
        List<CompanyVerificationResponse> content = page.getContent().stream()
                .map(this::buildVerificationResponse)
                .collect(Collectors.toList());

        return PageResponse.of(page, this::buildVerificationResponse);
    }

    @Transactional(readOnly = true)
    public List<VerificationEventResponse> getVerificationEvents(Long companyId) {
        return verificationEventRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(e -> VerificationEventResponse.builder()
                        .id(e.getId())
                        .companyId(e.getCompany().getId())
                        .fromStatus(e.getFromStatus())
                        .toStatus(e.getToStatus())
                        .actorEmail(e.getActorEmail())
                        .notes(e.getNotes())
                        .createdAt(e.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional
    public CompanyVerificationResponse handleAdminReviewAction(Long companyId, SuperAdminReviewActionRequest request, String actorEmail) {
        if (request.getAction() == null || request.getAction().isBlank()) {
            throw new BadRequestException("Action is required (APPROVE, REJECT, REQUEST_INFO, SUSPEND, REACTIVATE)");
        }

        String action = request.getAction().toUpperCase().trim();

        return switch (action) {
            case "APPROVE" -> approveCompany(companyId, actorEmail, request.getInternalNotes());
            case "REJECT" -> rejectCompany(companyId, request.getReason(), actorEmail, request.getInternalNotes());
            case "REQUEST_INFO" -> requestAdditionalInformation(companyId, request.getRequestedInformationItems(), actorEmail, request.getInternalNotes());
            case "SUSPEND" -> suspendCompany(companyId, request.getReason(), actorEmail, request.getInternalNotes());
            case "REACTIVATE" -> reactivateCompany(companyId, actorEmail, request.getInternalNotes());
            default -> throw new BadRequestException("Unsupported review action: " + action);
        };
    }

    @Transactional
    public CompanyVerificationResponse approveCompany(Long companyId, String actorEmail, String notes) {
        CompanyVerification verification = verificationRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification not found for company " + companyId));

        Company company = verification.getCompany();
        User reviewer = userRepository.findByEmail(actorEmail).orElse(null);

        if (reviewer != null && memberRepository.findByCompanyIdAndUserId(companyId, reviewer.getId())
                .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE).isPresent()) {
            throw new BadRequestException("Separation of duties violation: Reviewer cannot decide verification for an organization where they are an active member");
        }

        verificationEngine.transitionState(verification, VerificationStatus.APPROVED, actorEmail, notes != null ? notes : "Approved by Super Admin");
        verification.setReviewedBy(reviewer);
        verification.setReviewedAt(LocalDateTime.now());
        verification.setRejectionReason(null);
        verification.setAdditionalInfoRequested(null);
        verificationRepository.save(verification);

        company.setStatus("ACTIVE");
        company.setVerification("VERIFIED");
        company.setVerificationStatus(VerificationStatus.APPROVED.name());
        companyRepository.save(company);

        // Update onboarding checklist
        onboardingRepository.findByCompanyId(companyId).ifPresent(onboarding -> {
            onboarding.setVerificationCompleted(true);
            onboardingRepository.save(onboarding);
        });

        auditLogService.logAction(reviewer != null ? reviewer.getId() : null, actorEmail, company.getId(), company.getEmail(), "ORGANIZATION_APPROVED", "Approved company: " + company.getName());
        log.info("Company {} approved by {}", company.getName(), actorEmail);

        // Send Approval Email
        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("name", company.getContactPersonName() != null ? company.getContactPersonName() : "Company Admin");
            vars.put("companyName", company.getName());
            vars.put("portalUrl", "http://localhost:8080/company.html");

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .recipientEmail(company.getEmail())
                    .recipientName(company.getContactPersonName())
                    .subject("HirrApp — Company Verification Approved! 🎉 (" + company.getName() + ")")
                    .emailType(EmailType.COMPANY_VERIFICATION_APPROVED)
                    .templateVariables(vars)
                    .build();

            emailService.sendEmail(emailReq);
        } catch (Exception e) {
            log.warn("Failed to send approval email for company {}: {}", company.getName(), e.getMessage());
        }

        return buildVerificationResponse(verification);
    }

    @Transactional
    public CompanyVerificationResponse rejectCompany(Long companyId, String reason, String actorEmail, String notes) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("Rejection reason is required");
        }

        CompanyVerification verification = verificationRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification not found for company " + companyId));

        Company company = verification.getCompany();
        User reviewer = userRepository.findByEmail(actorEmail).orElse(null);

        if (reviewer != null && memberRepository.findByCompanyIdAndUserId(companyId, reviewer.getId())
                .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE).isPresent()) {
            throw new BadRequestException("Separation of duties violation: Reviewer cannot decide verification for an organization where they are an active member");
        }

        verificationEngine.transitionState(verification, VerificationStatus.REJECTED, actorEmail, "Rejected by Super Admin. Reason: " + reason + ". Notes: " + (notes != null ? notes : "N/A"));
        verification.setReviewedBy(reviewer);
        verification.setReviewedAt(LocalDateTime.now());
        verification.setRejectionReason(reason);
        verificationRepository.save(verification);

        company.setStatus("REJECTED");
        company.setVerification("REJECTED");
        company.setVerificationStatus(VerificationStatus.REJECTED.name());
        companyRepository.save(company);

        auditLogService.logAction(reviewer != null ? reviewer.getId() : null, actorEmail, company.getId(), company.getEmail(), "ORGANIZATION_REJECTED", "Rejected company: " + company.getName() + ". Reason: " + reason);
        log.info("Company {} rejected by {}. Reason: {}", company.getName(), actorEmail, reason);

        return buildVerificationResponse(verification);
    }

    @Transactional
    public CompanyVerificationResponse requestAdditionalInformation(Long companyId, List<String> requestedItems, String actorEmail, String notes) {
        if (requestedItems == null || requestedItems.isEmpty()) {
            throw new BadRequestException("At least one requested information item is required");
        }

        CompanyVerification verification = verificationRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification not found for company " + companyId));

        Company company = verification.getCompany();
        User reviewer = userRepository.findByEmail(actorEmail).orElse(null);

        String infoListStr = String.join("; ", requestedItems);
        verificationEngine.transitionState(verification, VerificationStatus.ADDITIONAL_INFO_REQUIRED, actorEmail, "Additional Information Requested: " + infoListStr);
        verification.setReviewedBy(reviewer);
        verification.setReviewedAt(LocalDateTime.now());
        verification.setAdditionalInfoRequested(infoListStr);
        verificationRepository.save(verification);

        company.setStatus("ACTION_REQUIRED");
        company.setVerification("ACTION_REQUIRED");
        company.setVerificationStatus(VerificationStatus.ADDITIONAL_INFO_REQUIRED.name());
        companyRepository.save(company);

        auditLogService.logAction(reviewer != null ? reviewer.getId() : null, actorEmail, company.getId(), company.getEmail(), "ADDITIONAL_INFORMATION_REQUESTED", "Requested additional information for: " + company.getName() + " -> " + infoListStr);

        // Send Action Required Email
        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("name", company.getContactPersonName() != null ? company.getContactPersonName() : "Company Admin");
            vars.put("companyName", company.getName());
            vars.put("requestedInfo", infoListStr);
            vars.put("portalUrl", "http://localhost:8080/company.html");

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .recipientEmail(company.getEmail())
                    .recipientName(company.getContactPersonName())
                    .subject("HirrApp — Action Required: Company Verification Updates Needed (" + company.getName() + ")")
                    .emailType(EmailType.COMPANY_VERIFICATION_ACTION_REQUIRED)
                    .templateVariables(vars)
                    .build();

            emailService.sendEmail(emailReq);
        } catch (Exception e) {
            log.warn("Failed to send action required email for company {}: {}", company.getName(), e.getMessage());
        }

        return buildVerificationResponse(verification);
    }

    @Transactional
    public CompanyVerificationResponse suspendCompany(Long companyId, String reason, String actorEmail, String notes) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("Suspension reason is required");
        }

        CompanyVerification verification = verificationRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification not found for company " + companyId));

        Company company = verification.getCompany();
        User reviewer = userRepository.findByEmail(actorEmail).orElse(null);

        verificationEngine.transitionState(verification, VerificationStatus.SUSPENDED, actorEmail, "Suspended by Super Admin. Reason: " + reason);
        verification.setReviewedBy(reviewer);
        verification.setReviewedAt(LocalDateTime.now());
        verification.setRejectionReason(reason);
        verificationRepository.save(verification);

        company.setStatus("SUSPENDED");
        company.setVerification("SUSPENDED");
        company.setVerificationStatus(VerificationStatus.SUSPENDED.name());
        companyRepository.save(company);

        auditLogService.logAction(reviewer != null ? reviewer.getId() : null, actorEmail, company.getId(), company.getEmail(), "ORGANIZATION_SUSPENDED", "Suspended company: " + company.getName() + ". Reason: " + reason);

        return buildVerificationResponse(verification);
    }

    @Transactional
    public CompanyVerificationResponse reactivateCompany(Long companyId, String actorEmail, String notes) {
        CompanyVerification verification = verificationRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification not found for company " + companyId));

        Company company = verification.getCompany();
        User reviewer = userRepository.findByEmail(actorEmail).orElse(null);

        verificationEngine.transitionState(verification, VerificationStatus.APPROVED, actorEmail, "Reactivated by Super Admin. Notes: " + (notes != null ? notes : "N/A"));
        verification.setReviewedBy(reviewer);
        verification.setReviewedAt(LocalDateTime.now());
        verification.setRejectionReason(null);
        verificationRepository.save(verification);

        company.setStatus("ACTIVE");
        company.setVerification("VERIFIED");
        company.setVerificationStatus(VerificationStatus.APPROVED.name());
        companyRepository.save(company);

        auditLogService.logAction(reviewer != null ? reviewer.getId() : null, actorEmail, company.getId(), company.getEmail(), "ORGANIZATION_REACTIVATED", "Reactivated organization: " + company.getName());

        return buildVerificationResponse(verification);
    }

    @Transactional
    public CompanyVerificationResponse resubmitRequestedInformation(Long companyId, String resubmittedDetails, String actorEmail) {
        CompanyVerification verification = verificationRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification not found for company " + companyId));

        Company company = verification.getCompany();

        verificationEngine.transitionState(verification, VerificationStatus.UNDER_REVIEW, actorEmail, "Owner resubmitted requested information: " + resubmittedDetails);
        verification.setAdditionalInfoRequested(null);
        verificationRepository.save(verification);

        company.setStatus("UNDER_REVIEW");
        company.setVerification("PENDING");
        company.setVerificationStatus(VerificationStatus.UNDER_REVIEW.name());
        companyRepository.save(company);

        auditLogService.logAction(null, actorEmail, company.getId(), company.getEmail(), "ORGANIZATION_RESUBMITTED", "Owner resubmitted requested information for verification review");

        return buildVerificationResponse(verification);
    }

    private CompanyVerificationResponse buildVerificationResponse(CompanyVerification verification) {
        Company company = verification.getCompany();
        List<String> riskReasons = verification.getRiskReasons() != null ?
                List.of(verification.getRiskReasons().split("; ")) : List.of();

        return CompanyVerificationResponse.builder()
                .id(verification.getId())
                .companyId(company.getId())
                .companyName(company.getName())
                .legalName(company.getLegalRegisteredName())
                .domain(company.getDomain())
                .website(company.getWebsite())
                .ownerName(company.getContactPersonName())
                .ownerEmail(company.getEmail())
                .ownerPhone(company.getPhone())
                .status(verification.getStatus())
                .riskLevel(verification.getRiskLevel())
                .riskScore(verification.getRiskScore())
                .emailVerified(verification.isEmailVerified())
                .domainMatched(verification.isDomainMatched())
                .websiteVerified(verification.isWebsiteVerified())
                .duplicateCheckStatus(verification.getDuplicateCheckStatus())
                .riskReasons(riskReasons)
                .additionalInfoRequested(verification.getAdditionalInfoRequested())
                .rejectionReason(verification.getRejectionReason())
                .reviewedByEmail(verification.getReviewedBy() != null ? verification.getReviewedBy().getEmail() : null)
                .reviewedAt(verification.getReviewedAt())
                .createdAt(verification.getCreatedAt())
                .updatedAt(verification.getUpdatedAt())
                .build();
    }
}

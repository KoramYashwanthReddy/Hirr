package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.company.dto.CompanyRegistrationRequest;
import com.hyrrapp.modules.company.dto.CompanyRegistrationResponse;
import com.hyrrapp.modules.company.dto.CompanyVerificationResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyDocumentRepository;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOnboardingRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyRegistrationService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyVerificationRepository verificationRepository;
    private final CompanyOnboardingRepository onboardingRepository;
    private final CompanyDocumentRepository companyDocumentRepository;
    private final DuplicateCompanyDetectorService duplicateDetectorService;
    private final RiskEvaluationService riskEvaluationService;
    private final CompanyVerificationEngine verificationEngine;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final EmailCommunicationService emailService;
    private final SuperAdminAuditLogService auditLogService;

    @Transactional
    public CompanyRegistrationResponse registerCompany(CompanyRegistrationRequest request) {
        return registerCompany(request, null, null);
    }

    @Transactional
    public CompanyRegistrationResponse registerCompany(CompanyRegistrationRequest request, MultipartFile[] files, String[] docTypes) {
        String normalizedWorkEmail = request.getWorkEmail().trim().toLowerCase();
        String companyName = request.getLegalName().trim();
        String website = request.getWebsite().trim();
        String extractedDomain = duplicateDetectorService.extractDomainFromUrl(website);

        // Domain Matching Logic (owner email domain vs website domain)
        String ownerEmailDomain = normalizedWorkEmail.contains("@") ? normalizedWorkEmail.substring(normalizedWorkEmail.indexOf('@') + 1) : "";
        boolean domainMatched = !ownerEmailDomain.isBlank() && !extractedDomain.isBlank() && ownerEmailDomain.equalsIgnoreCase(extractedDomain);

        // 1. Owner User Account handling
        User ownerUser = userRepository.findByEmail(normalizedWorkEmail).orElse(null);
        if (ownerUser == null) {
            ownerUser = User.builder()
                    .firstName(request.getFirstName().trim())
                    .lastName(request.getLastName().trim())
                    .name((request.getFirstName().trim() + " " + request.getLastName().trim()).trim())
                    .email(normalizedWorkEmail)
                    .password(passwordEncoder.encode(request.getPassword()))
                    .role(Role.COMPANY_OWNER) // Registering user receives COMPANY_OWNER role
                    .active(true)
                    .build();
            ownerUser = userRepository.save(ownerUser);
            auditLogService.logAction(null, normalizedWorkEmail, ownerUser.getId(), normalizedWorkEmail, "USER_REGISTERED", "Registered owner account during company onboarding");
        } else {
            // Update role if user is present
            if (ownerUser.getRole() == Role.USER) {
                ownerUser.setRole(Role.COMPANY_OWNER);
                ownerUser = userRepository.save(ownerUser);
            }
        }

        // 2. Duplicate Detection
        DuplicateCompanyDetectorService.DuplicateCheckResult duplicateResult = duplicateDetectorService.evaluateDuplicate(
                companyName,
                extractedDomain,
                website,
                request.getRegistrationNumber(),
                request.getTaxId()
        );

        // 3. Risk Evaluation
        RiskEvaluationService.RiskEvaluationResult riskResult = riskEvaluationService.evaluateRisk(
                normalizedWorkEmail,
                website,
                domainMatched,
                duplicateResult,
                request.getPhone(),
                request.getTaxId(),
                request.getRegistrationNumber(),
                request.getDescription()
        );

        // 4. Create Organization / Company Entity
        Company company = Company.builder()
                .name(companyName)
                .legalRegisteredName(companyName)
                .domain(extractedDomain)
                .website(website)
                .industry(request.getIndustry())
                .companySize(request.getCompanySize())
                .email(normalizedWorkEmail)
                .phone(request.getPhone())
                .country(request.getCountry())
                .state(request.getState())
                .city(request.getCity())
                .description(request.getDescription())
                .contactPersonName(ownerUser.getName())
                .contactEmail(normalizedWorkEmail)
                .contactPhone(request.getPhone())
                .businessRegistrationNo(request.getRegistrationNumber())
                .taxIdEin(request.getTaxId())
                .foundedYear(request.getFoundedYear())
                .companyType(request.getCompanyType())
                .annualHiringVolume(request.getAnnualHiringVolume())
                .primaryHiringRegions(request.getPrimaryHiringRegions())
                .expectedRecruiters(request.getExpectedRecruiters() != null ? request.getExpectedRecruiters() : 1)
                .expectedInterviewers(request.getExpectedInterviewers() != null ? request.getExpectedInterviewers() : 1)
                .riskScore(riskResult.getScore())
                .riskLevel(riskResult.getLevel().name())
                .status("PENDING_VERIFICATION")
                .verification("PENDING")
                .verificationStatus(VerificationStatus.SUBMITTED.name())
                .membersCount(1)
                .jobsCount(0)
                .build();

        Company savedCompany = companyRepository.save(company);

        // 5. Establish Organization Membership link (COMPANY_OWNER relationship)
        CompanyMember ownerMembership = CompanyMember.builder()
                .company(savedCompany)
                .user(ownerUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .joinedAt(LocalDateTime.now())
                .build();
        companyMemberRepository.save(ownerMembership);

        // 6. Create Verification Entity & State Machine Initial Token
        String emailToken = UUID.randomUUID().toString();
        CompanyVerification verification = CompanyVerification.builder()
                .company(savedCompany)
                .status(VerificationStatus.SUBMITTED)
                .riskLevel(riskResult.getLevel())
                .riskScore(riskResult.getScore())
                .emailVerified(false)
                .domainMatched(domainMatched)
                .websiteVerified(true)
                .duplicateCheckStatus(duplicateResult.getStatus())
                .riskReasons(String.join("; ", riskResult.getReasons()))
                .emailVerificationToken(emailToken)
                .emailVerificationTokenExpiresAt(LocalDateTime.now().plusDays(3))
                .build();
        verification = verificationRepository.save(verification);

        // 7. Create Onboarding Checklist entity
        CompanyOnboarding onboarding = CompanyOnboarding.builder()
                .company(savedCompany)
                .profileCompleted(true)
                .verificationCompleted(false)
                .teamInvited(false)
                .firstJobCreated(false)
                .workflowConfigured(false)
                .notificationsConfigured(false)
                .progressPercentage(35)
                .build();
        onboardingRepository.save(onboarding);

        auditLogService.logAction(ownerUser.getId(), ownerUser.getEmail(), savedCompany.getId(), savedCompany.getEmail(), "ORGANIZATION_CREATED", "Registered company: " + savedCompany.getName() + " with Risk Level: " + riskResult.getLevel());
        auditLogService.logAction(ownerUser.getId(), ownerUser.getEmail(), savedCompany.getId(), savedCompany.getEmail(), "RISK_ASSESSMENT_COMPLETED", "Risk Score: " + riskResult.getScore() + " (" + riskResult.getLevel() + "). Reasons: " + String.join(", ", riskResult.getReasons()));

        // 8. Auto Approval vs Manual Review Routing
        boolean autoApprove = (riskResult.getLevel() == RiskLevel.LOW && domainMatched && duplicateResult.getStatus() == DuplicateCheckStatus.NO_MATCH);
        String finalMessage;

        if (autoApprove) {
            verificationEngine.transitionState(verification, VerificationStatus.APPROVED, "system@hyrrapp.com", "Auto-approved due to LOW risk score and verified company domain match");
            savedCompany.setStatus("ACTIVE");
            savedCompany.setVerification("VERIFIED");
            savedCompany.setVerificationStatus(VerificationStatus.APPROVED.name());
            companyRepository.save(savedCompany);

            onboarding.setVerificationCompleted(true);
            onboardingRepository.save(onboarding);

            auditLogService.logAction(null, "system@hyrrapp.com", savedCompany.getId(), savedCompany.getEmail(), "ORGANIZATION_AUTO_APPROVED", "Company auto-approved cleanly.");
            finalMessage = "Congratulations! Your company registration has been auto-verified and your workspace is now active.";
        } else {
            verificationEngine.transitionState(verification, VerificationStatus.UNDER_REVIEW, "system@hyrrapp.com", "Routed to Super Admin Manual Review Queue due to risk evaluation signals (" + riskResult.getLevel() + ")");
            savedCompany.setStatus("UNDER_REVIEW");
            savedCompany.setVerification("PENDING");
            savedCompany.setVerificationStatus(VerificationStatus.UNDER_REVIEW.name());
            companyRepository.save(savedCompany);

            finalMessage = "Your company registration has been submitted and is currently under review by our compliance team.";
        }

        // Send Email Verification / Registration Email
        try {
            Map<String, Object> vars = new HashMap<>();
            String fullName = ownerUser.getName() != null && !ownerUser.getName().isBlank()
                    ? ownerUser.getName()
                    : (ownerUser.getFirstName() != null ? ownerUser.getFirstName() : "Company Owner");

            vars.put("name", fullName);
            vars.put("companyName", savedCompany.getName());
            vars.put("businessEmail", ownerUser.getEmail());
            vars.put("status", savedCompany.getStatus() != null ? savedCompany.getStatus() : "UNDER_REVIEW");
            vars.put("verificationStatus", savedCompany.getVerificationStatus() != null ? savedCompany.getVerificationStatus() : "PENDING");
            vars.put("riskLevel", riskResult != null && riskResult.getLevel() != null ? riskResult.getLevel().name() : "LOW");
            vars.put("riskScore", riskResult != null ? String.valueOf(riskResult.getScore()) : "0");
            vars.put("domainMatched", domainMatched ? "Verified Official Domain" : "Standard Domain");
            vars.put("verificationToken", emailToken != null ? emailToken : "");
            vars.put("registrationDate", java.time.LocalDate.now().toString());
            vars.put("portalUrl", "http://localhost:8080/company.html");

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .recipientEmail(ownerUser.getEmail())
                    .recipientName(fullName)
                    .subject("Welcome to HirrApp — Company Registration Received (" + savedCompany.getName() + ")")
                    .emailType(EmailType.COMPANY_REGISTRATION_RECEIVED)
                    .templateVariables(vars)
                    .build();

            emailService.sendEmail(emailReq);
        } catch (Exception e) {
            log.warn("Failed to send company registration email to {}: {}", ownerUser.getEmail(), e.getMessage());
        }

        // 7.5. Process Uploaded Verification Documents
        int savedDocsCount = 0;
        if (files != null && files.length > 0) {
            for (int i = 0; i < files.length; i++) {
                MultipartFile file = files[i];
                if (file != null && !file.isEmpty()) {
                    String docType = (docTypes != null && i < docTypes.length && docTypes[i] != null && !docTypes[i].isBlank())
                            ? docTypes[i] : "VERIFICATION_DOCUMENT";
                    String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.pdf";
                    double sizeInMb = (double) file.getSize() / (1024 * 1024);
                    String fileSizeStr = String.format("%.1f MB", sizeInMb < 0.1 ? 0.1 : sizeInMb);

                    try {
                        CompanyDocument doc = CompanyDocument.builder()
                                .company(savedCompany)
                                .fileName(fileName)
                                .docType(docType)
                                .fileSize(fileSizeStr)
                                .fileData(file.getBytes())
                                .status("VERIFIED")
                                .uploadedAt(LocalDateTime.now())
                                .build();
                        CompanyDocument savedDoc = companyDocumentRepository.save(doc);
                        savedDocsCount++;

                        // If it's a company logo, update company logoUrl
                        if ("logoDoc".equalsIgnoreCase(docType) || "COMPANY_LOGO".equalsIgnoreCase(docType)) {
                            savedCompany.setLogoUrl("/api/company/" + savedCompany.getId() + "/documents/" + savedDoc.getId() + "/download");
                            savedCompany = companyRepository.save(savedCompany);
                        }

                        auditLogService.logAction(ownerUser.getId(), ownerUser.getEmail(), savedCompany.getId(), savedCompany.getEmail(),
                                "DOCUMENT_UPLOADED", "Uploaded verification document: " + fileName + " (" + docType + ")");
                    } catch (Exception e) {
                        log.error("Failed to save verification document {} during registration: {}", fileName, e.getMessage());
                    }
                }
            }
        }

        // Generate JWT Token for seamless login
        com.hyrrapp.modules.auth.security.UserPrincipal principal = com.hyrrapp.modules.auth.security.UserPrincipal.create(ownerUser);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        String jwtToken = tokenProvider.generateToken(authentication);

        return CompanyRegistrationResponse.builder()
                .companyId(savedCompany.getId())
                .companyName(savedCompany.getName())
                .domain(savedCompany.getDomain())
                .status(savedCompany.getStatus())
                .verificationStatus(verification.getStatus())
                .emailVerified(verification.isEmailVerified())
                .domainMatched(domainMatched)
                .riskLevel(riskResult.getLevel())
                .riskScore(riskResult.getScore())
                .ownerEmail(ownerUser.getEmail())
                .token(jwtToken)
                .message(finalMessage)
                .uploadedDocumentsCount(savedDocsCount)
                .build();
    }

    @Transactional
    public void verifyEmailToken(String token) {
        CompanyVerification verification = verificationRepository.findByEmailVerificationToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or expired email verification token"));

        verification.setEmailVerified(true);
        verification.setEmailVerificationToken(null);
        verificationRepository.save(verification);

        auditLogService.logAction(null, verification.getCompany().getEmail(), verification.getCompany().getId(), verification.getCompany().getEmail(), "EMAIL_VERIFIED", "Company owner verified work email successfully");
    }

    @Transactional(readOnly = true)
    public CompanyVerificationResponse getVerificationStatus(Long companyId) {
        CompanyVerification verification = verificationRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification details not found for company " + companyId));

        Company company = verification.getCompany();
        User owner = companyMemberRepository.findByCompanyIdAndRole(companyId, CompanyRole.COMPANY_OWNER)
                .stream().findFirst().map(CompanyMember::getUser).orElse(null);

        List<String> riskReasons = verification.getRiskReasons() != null ?
                List.of(verification.getRiskReasons().split("; ")) : List.of();

        return CompanyVerificationResponse.builder()
                .id(verification.getId())
                .companyId(company.getId())
                .companyName(company.getName())
                .legalName(company.getLegalRegisteredName())
                .domain(company.getDomain())
                .website(company.getWebsite())
                .ownerName(owner != null ? owner.getName() : "N/A")
                .ownerEmail(owner != null ? owner.getEmail() : company.getEmail())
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

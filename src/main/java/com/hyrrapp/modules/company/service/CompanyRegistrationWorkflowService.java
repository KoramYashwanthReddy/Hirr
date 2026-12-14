package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyRegistrationWorkflowService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyVerificationCaseRepository verificationCaseRepository;
    private final VerificationStageRepository stageRepository;
    private final VerificationSignalRepository signalRepository;
    private final DuplicateCompanyDetectorService duplicateDetectorService;
    private final CompanyWorkflowEngineService workflowEngineService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final EmailCommunicationService emailService;
    private final NotificationService notificationService;
    private final SuperAdminAuditLogService auditLogService;

    @Transactional
    public RegistrationDraftResponse saveDraft(String userEmail, RegistrationDraftRequest request) {
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));

        Map<String, Object> state = new HashMap<>(user.getOnboardingState());
        Map<String, Object> draft = new HashMap<>();
        draft.put("currentStep", request.getCurrentStep() != null ? request.getCurrentStep() : 1);
        draft.put("draft", request.getDraftData() != null ? request.getDraftData() : Map.of());
        draft.put("updatedAt", LocalDateTime.now().toString());
        state.put("registrationDraft", draft);
        user.setOnboardingState(state);
        userRepository.save(user);
        return mapToDraftResponse(draft);
    }

    @Transactional(readOnly = true)
    public RegistrationDraftResponse getDraft(String userEmail) {
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));

        Object rawDraft = user.getOnboardingState().get("registrationDraft");
        if (!(rawDraft instanceof Map<?, ?> rawMap)) {
            return RegistrationDraftResponse.builder().currentStep(1).draftData(Map.of()).build();
        }
        Map<String, Object> draft = new HashMap<>();
        rawMap.forEach((key, value) -> draft.put(String.valueOf(key), value));
        return mapToDraftResponse(draft);
    }

    @Transactional
    public Map<String, Object> submitRegistration(RegistrationSubmissionRequest request) {
        OwnerAccountRequest ownerReq = request.getOwnerAccount();
        CompanyProfileRequest companyReq = request.getCompanyProfile();
        BusinessProfileRequest businessReq = request.getBusinessProfile();

        // 1. Password match check
        if (!ownerReq.getPassword().equals(ownerReq.getConfirmPassword())) {
            throw new BadRequestException("Password and confirm password do not match");
        }

        String normalizedEmail = ownerReq.getWorkEmail().trim().toLowerCase();
        String website = companyReq.getWebsite().trim();
        String extractedWebsiteDomain = duplicateDetectorService.extractDomainFromUrl(website);
        String ownerDomain = normalizedEmail.contains("@") ? normalizedEmail.substring(normalizedEmail.indexOf('@') + 1) : "";
        boolean domainMatched = !ownerDomain.isBlank() && !extractedWebsiteDomain.isBlank() && ownerDomain.equalsIgnoreCase(extractedWebsiteDomain);

        // 2. Owner User Account lookup or creation
        User ownerUser = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (ownerUser == null) {
            ownerUser = User.builder()
                    .firstName(ownerReq.getFirstName().trim())
                    .lastName(ownerReq.getLastName().trim())
                    .name((ownerReq.getFirstName().trim() + " " + ownerReq.getLastName().trim()).trim())
                    .email(normalizedEmail)
                    .password(passwordEncoder.encode(ownerReq.getPassword()))
                    .phone(ownerReq.getPhone())
                    .title(ownerReq.getTitle())
                    .role(Role.COMPANY_OWNER)
                    .active(true)
                    .build();
            ownerUser = userRepository.save(ownerUser);
        } else {
            // Check if user already owns an active company case
            if (verificationCaseRepository.findByOwnerUserId(ownerUser.getId()).isPresent()) {
                throw new DuplicateResourceException("Company registration submission already exists for user: " + normalizedEmail);
            }
            ownerUser.setFirstName(ownerReq.getFirstName().trim());
            ownerUser.setLastName(ownerReq.getLastName().trim());
            ownerUser.setName((ownerReq.getFirstName().trim() + " " + ownerReq.getLastName().trim()).trim());
            if (ownerReq.getPhone() != null) ownerUser.setPhone(ownerReq.getPhone());
            if (ownerReq.getTitle() != null) ownerUser.setTitle(ownerReq.getTitle());
            ownerUser = userRepository.save(ownerUser);
        }

        // 3. Duplicate Detection Check
        DuplicateCompanyDetectorService.DuplicateCheckResult duplicateResult = duplicateDetectorService.evaluateDuplicate(
                companyReq.getLegalName().trim(),
                extractedWebsiteDomain,
                website,
                companyReq.getRegistrationNumber(),
                companyReq.getTaxId()
        );
        if (duplicateResult.getStatus() == DuplicateCheckStatus.CONFIRMED_MATCH) {
            throw new DuplicateResourceException("A company with the submitted business identifier or domain already exists");
        }

        // 4. Create Organization Company record under UNDER_VERIFICATION status
        String primaryRegionsStr = businessReq.getPrimaryHiringRegions() != null ?
                businessReq.getPrimaryHiringRegions().stream().map(Enum::name).collect(Collectors.joining(", ")) : "";

        Company company = Company.builder()
                .name(companyReq.getDisplayName().trim())
                .legalRegisteredName(companyReq.getLegalName().trim())
                .domain(extractedWebsiteDomain)
                .website(website)
                .industry(companyReq.getIndustry().trim())
                .email(normalizedEmail)
                .phone(ownerReq.getPhone())
                .country(companyReq.getCountry().trim())
                .state(companyReq.getState().trim())
                .city(companyReq.getCity().trim())
                .address(companyReq.getCity().trim() + ", " + companyReq.getState().trim() + " " + companyReq.getPostalCode().trim() + ", " + companyReq.getCountry().trim())
                .description(companyReq.getDescription())
                .contactPersonName(ownerUser.getName())
                .contactJobTitle(ownerReq.getTitle())
                .contactEmail(normalizedEmail)
                .contactPhone(ownerReq.getPhone())
                .businessRegistrationNo(companyReq.getRegistrationNumber())
                .taxIdEin(companyReq.getTaxId() != null ? companyReq.getTaxId() : companyReq.getEinNumber())
                .companyType(companyReq.getCompanyType().name())
                .annualHiringVolume(businessReq.getAnnualHiringVolume())
                .primaryHiringRegions(primaryRegionsStr)
                .expectedRecruiters(businessReq.getExpectedRecruiters() != null ? businessReq.getExpectedRecruiters() : 1)
                .expectedInterviewers(businessReq.getExpectedInterviewers() != null ? businessReq.getExpectedInterviewers() : 1)
                .status("UNDER_VERIFICATION")
                .verification("PENDING")
                .verificationStatus(VerificationCaseStatus.SUBMITTED.name())
                .membersCount(1)
                .jobsCount(0)
                .build();

        Company savedCompany = companyRepository.save(company);
        Object ownerDraft = ownerUser.getOnboardingState().get("registrationDraft");
        if (ownerDraft instanceof Map<?, ?> rawDraft) {
            Map<String, Object> draft = new HashMap<>();
            rawDraft.forEach((key, value) -> draft.put(String.valueOf(key), value));
            savedCompany.setRegistrationDraft(draft);
            companyRepository.save(savedCompany);
        }

        // 5. Establish Member Relationship
        CompanyMember member = CompanyMember.builder()
                .company(savedCompany)
                .user(ownerUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .joinedAt(LocalDateTime.now())
                .build();
        companyMemberRepository.save(member);

        // 6. Generate Unique Verification Case Number (HIRR-VER-yyyy-XXXXXX)
        String year = String.valueOf(LocalDate.now().getYear());
        String randomSeq = String.format("%06d", new Random().nextInt(999999));
        String caseNumber = "HIRR-VER-" + year + "-" + randomSeq;

        CompanyVerificationCase vCase = CompanyVerificationCase.builder()
                .caseNumber(caseNumber)
                .company(savedCompany)
                .ownerUser(ownerUser)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_INFORMATION)
                .priority("MEDIUM")
                .submittedAt(LocalDateTime.now())
                .build();

        vCase = verificationCaseRepository.save(vCase);

        // 7. Initialize Verification Stages
        List<VerificationStage> stages = workflowEngineService.initializeDefaultStages(vCase);

        // 8. Create Verification Signals
        createSignal(vCase, "EMAIL_DOMAIN_MATCH", domainMatched ? "PASS" : "WARNING",
                domainMatched ? "Owner email domain matches website domain (" + ownerDomain + ")" : "Owner email domain (" + ownerDomain + ") differs from website domain (" + extractedWebsiteDomain + ")");

        createSignal(vCase, "DUPLICATE_COMPANY_CHECK", duplicateResult.getStatus().name(),
                duplicateResult.getMatchedDetails());

        // 9. Create Onboarding record
        Map<String, Object> onboarding = new HashMap<>(savedCompany.getOnboardingState());
        onboarding.put("profile_completed", true);
        onboarding.put("verification_completed", false);
        onboarding.put("team_invited", false);
        onboarding.put("first_job_created", false);
        onboarding.put("workflow_configured", false);
        onboarding.put("notifications_configured", false);
        onboarding.put("progress_percentage", 25);
        savedCompany.setOnboardingState(onboarding);
        companyRepository.save(savedCompany);

        // 10. Clean up draft if exists
        Map<String, Object> ownerState = new HashMap<>(ownerUser.getOnboardingState());
        ownerState.remove("registrationDraft");
        ownerUser.setOnboardingState(ownerState);
        userRepository.save(ownerUser);

        // 11. Audit Events & Super Admin Audit Logging
        workflowEngineService.logAuditEvent(vCase, ownerUser.getEmail(), "REGISTRATION_SUBMITTED", "REGISTRATION",
                "Submitted company registration for " + savedCompany.getName() + " (Case: " + caseNumber + ")");
        auditLogService.logAction(ownerUser.getId(), ownerUser.getEmail(), savedCompany.getId(), savedCompany.getEmail(),
                "COMPANY_REGISTRATION_SUBMITTED", "Submitted registration case: " + caseNumber);

        // 12. Notify Owner & Send Registration Submitted Email
        try {
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(ownerUser.getId())
                    .type(com.hyrrapp.modules.notification.entity.NotificationType.COMPANY_REGISTRATION_RECEIVED)
                    .title("Company Registration Submitted")
                    .message("Your company registration for " + savedCompany.getName() + " (Case: " + caseNumber + ") has been submitted for HirrApp verification.")
                    .relatedResourceType(com.hyrrapp.modules.notification.entity.RelatedResourceType.VERIFICATION_CASE)
                    .relatedResourceId(vCase.getId())
                    .idempotencyKey("tenant:" + savedCompany.getId() + ":verification:registration-received:case:" + vCase.getId())
                    .build();
            notificationService.createNotification(cmd);
        } catch (Exception e) {
            log.warn("Failed to create registration submission notification: {}", e.getMessage());
        }

        try {
            Map<String, Object> vars = Map.of(
                    "name", ownerUser.getName(),
                    "companyName", savedCompany.getName(),
                    "caseNumber", caseNumber,
                    "caseId", vCase.getId(),
                    "submittedDate", LocalDate.now().toString(),
                    "portalUrl", "/app/company-owner/verification/verification.html"
            );

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .userId(ownerUser.getId())
                    .recipientEmail(ownerUser.getEmail())
                    .recipientName(ownerUser.getName())
                    .subject("HirrApp Registration Submitted — Case " + caseNumber)
                    .emailType(EmailType.COMPANY_REGISTRATION_RECEIVED)
                    .templateVariables(vars)
                    .relatedResourceType("VERIFICATION_CASE")
                    .relatedResourceId(vCase.getId())
                    .idempotencyKey("tenant:" + savedCompany.getId() + ":verification-email:registration-received:case:" + vCase.getId())
                    .build();
            emailService.sendEmail(emailReq);
        } catch (Exception e) {
            log.warn("Failed to send registration submitted email: {}", e.getMessage());
        }

        // 13. Generate JWT Token
        UserPrincipal principal = UserPrincipal.create(ownerUser);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        String jwtToken = tokenProvider.generateToken(authentication);

        Map<String, Object> response = new HashMap<>();
        response.put("token", jwtToken);
        response.put("caseNumber", caseNumber);
        response.put("caseId", vCase.getId());
        response.put("companyId", savedCompany.getId());
        response.put("companyName", savedCompany.getName());
        response.put("status", vCase.getStatus().name());
        response.put("ownerEmail", ownerUser.getEmail());
        response.put("message", "Company registration submitted successfully for verification.");

        return response;
    }

    private void createSignal(CompanyVerificationCase vCase, String type, String status, String details) {
        VerificationSignal signal = VerificationSignal.builder()
                .verificationCase(vCase)
                .signalType(type)
                .status(status)
                .details(details)
                .build();
        signalRepository.save(signal);
    }

    private RegistrationDraftResponse mapToDraftResponse(Map<String, Object> draft) {
        Map<String, Object> data = new HashMap<>();
        if (draft.get("draft") instanceof Map<?, ?> raw) {
            raw.forEach((key, value) -> data.put(String.valueOf(key), value));
        }
        return RegistrationDraftResponse.builder()
                .currentStep(draft.get("currentStep") instanceof Number step ? step.intValue() : 1)
                .draftData(data)
                .updatedAt(draft.get("updatedAt") != null ? String.valueOf(draft.get("updatedAt")) : null)
                .build();
    }
}

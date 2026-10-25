package com.hyrrapp.common.saga.workflow;

import com.hyrrapp.common.saga.*;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOnboardingRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Production implementation of the Company Onboarding & Verification Saga (Module 17).
 * Coordinates local transactions across:
 * 1. Company Organization Profile Creation
 * 2. Owner User Account & Role Provisioning
 * 3. Membership Linking & Permission Establishment
 * 4. Verification Case Initialization
 * 5. Onboarding & Entitlement Tracking
 * 6. External Communication Dispatch (Irreversible step)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompanyOnboardingSagaDefinition implements SagaDefinition<CompanyOnboardingContext> {

    public static final String SAGA_TYPE = "COMPANY_ONBOARDING_SAGA";

    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyVerificationCaseRepository verificationCaseRepository;
    private final CompanyOnboardingRepository onboardingRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;

    @Override
    public String getSagaType() {
        return SAGA_TYPE;
    }

    @Override
    public int getVersion() {
        return 1;
    }

    @Override
    public Class<CompanyOnboardingContext> getContextClass() {
        return CompanyOnboardingContext.class;
    }

    @Override
    public List<SagaStep<CompanyOnboardingContext>> getSteps() {
        return List.of(
                new CreateCompanyProfileStep(),
                new ProvisionOwnerAccountStep(),
                new EstablishMembershipStep(),
                new InitializeVerificationCaseStep(),
                new ProvisionOnboardingAndEntitlementsStep(),
                new DispatchWelcomeCommunicationsStep()
        );
    }

    // ==========================================
    // STEP 1: CREATE COMPANY PROFILE
    // ==========================================
    class CreateCompanyProfileStep implements SagaStep<CompanyOnboardingContext> {

        @Override
        public String getStepName() {
            return "CREATE_COMPANY_PROFILE";
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaStepResult execute(String sagaId, CompanyOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 1: CreateCompanyProfile for {}", sagaId, ctx.getLegalName());

            Company company = Company.builder()
                    .name(ctx.getDisplayName() != null ? ctx.getDisplayName() : ctx.getLegalName())
                    .legalRegisteredName(ctx.getLegalName())
                    .website(ctx.getWebsite())
                    .email(ctx.getWorkEmail())
                    .phone(ctx.getPhone())
                    .industry(ctx.getIndustry())
                    .country(ctx.getCountry())
                    .state(ctx.getState())
                    .city(ctx.getCity())
                    .taxIdEin(ctx.getTaxId())
                    .businessRegistrationNo(ctx.getRegistrationNumber())
                    .status("UNDER_VERIFICATION")
                    .verification("PENDING")
                    .verificationStatus("SUBMITTED")
                    .membersCount(1)
                    .jobsCount(0)
                    .build();

            company = companyRepository.save(company);
            ctx.setCompanyId(company.getId());

            return SagaStepResult.success(Map.of("companyId", company.getId() != null ? company.getId() : 0L));
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaCompensationResult compensate(String sagaId, CompanyOnboardingContext ctx) {
            log.warn("[Saga: {}] Compensating Step 1: Cancelling company profile id: {}", sagaId, ctx.getCompanyId());
            if (ctx.getCompanyId() != null) {
                companyRepository.findById(ctx.getCompanyId()).ifPresent(c -> {
                    c.setStatus("ONBOARDING_CANCELLED");
                    c.setVerification("CANCELLED");
                    companyRepository.save(c);
                });
            }
            return SagaCompensationResult.success();
        }
    }

    // ==========================================
    // STEP 2: PROVISION OWNER ACCOUNT
    // ==========================================
    class ProvisionOwnerAccountStep implements SagaStep<CompanyOnboardingContext> {

        @Override
        public String getStepName() {
            return "PROVISION_OWNER_ACCOUNT";
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaStepResult execute(String sagaId, CompanyOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 2: ProvisionOwnerAccount for email: {}", sagaId, ctx.getWorkEmail());

            String normalizedEmail = ctx.getWorkEmail().trim().toLowerCase();
            User user = userRepository.findByEmail(normalizedEmail).orElse(null);

            if (user == null) {
                String encodedPwd = ctx.getRawPassword() != null ? passwordEncoder.encode(ctx.getRawPassword()) : passwordEncoder.encode(UUID.randomUUID().toString());
                user = User.builder()
                        .firstName(ctx.getOwnerFirstName())
                        .lastName(ctx.getOwnerLastName())
                        .name((ctx.getOwnerFirstName() + " " + ctx.getOwnerLastName()).trim())
                        .email(normalizedEmail)
                        .password(encodedPwd)
                        .phone(ctx.getPhone())
                        .title(ctx.getTitle())
                        .role(Role.COMPANY_OWNER)
                        .active(true)
                        .build();
                user = userRepository.save(user);
                ctx.setUserNewlyCreated(true);
            } else {
                user.setRole(Role.COMPANY_OWNER);
                user = userRepository.save(user);
                ctx.setUserNewlyCreated(false);
            }

            ctx.setOwnerUserId(user.getId());
            return SagaStepResult.success(Map.of("ownerUserId", user.getId() != null ? user.getId() : 0L));
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaCompensationResult compensate(String sagaId, CompanyOnboardingContext ctx) {
            log.warn("[Saga: {}] Compensating Step 2: Reverting owner user id: {}", sagaId, ctx.getOwnerUserId());
            if (ctx.getOwnerUserId() != null) {
                userRepository.findById(ctx.getOwnerUserId()).ifPresent(u -> {
                    if (ctx.isUserNewlyCreated()) {
                        u.setActive(false);
                    } else {
                        u.setRole(Role.USER);
                    }
                    userRepository.save(u);
                });
            }
            return SagaCompensationResult.success();
        }
    }

    // ==========================================
    // STEP 3: ESTABLISH MEMBERSHIP
    // ==========================================
    class EstablishMembershipStep implements SagaStep<CompanyOnboardingContext> {

        @Override
        public String getStepName() {
            return "ESTABLISH_MEMBERSHIP";
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaStepResult execute(String sagaId, CompanyOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 3: EstablishMembership between company {} and user {}",
                    sagaId, ctx.getCompanyId(), ctx.getOwnerUserId());

            Company company = companyRepository.findById(ctx.getCompanyId())
                    .orElseThrow(() -> new IllegalStateException("Company not found: " + ctx.getCompanyId()));
            User user = userRepository.findById(ctx.getOwnerUserId())
                    .orElseThrow(() -> new IllegalStateException("User not found: " + ctx.getOwnerUserId()));

            CompanyMember member = CompanyMember.builder()
                    .company(company)
                    .user(user)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .joinedAt(LocalDateTime.now())
                    .build();

            member = companyMemberRepository.save(member);
            ctx.setMembershipId(member.getId());

            return SagaStepResult.success(Map.of("membershipId", member.getId() != null ? member.getId() : 0L));
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaCompensationResult compensate(String sagaId, CompanyOnboardingContext ctx) {
            log.warn("[Saga: {}] Compensating Step 3: Deactivating membership id: {}", sagaId, ctx.getMembershipId());
            if (ctx.getMembershipId() != null) {
                companyMemberRepository.findById(ctx.getMembershipId()).ifPresent(m -> {
                    m.setStatus(CompanyMemberStatus.INACTIVE);
                    companyMemberRepository.save(m);
                });
            }
            return SagaCompensationResult.success();
        }
    }

    // ==========================================
    // STEP 4: INITIALIZE VERIFICATION CASE
    // ==========================================
    class InitializeVerificationCaseStep implements SagaStep<CompanyOnboardingContext> {

        @Override
        public String getStepName() {
            return "INITIALIZE_VERIFICATION_CASE";
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaStepResult execute(String sagaId, CompanyOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 4: InitializeVerificationCase for company {}", sagaId, ctx.getCompanyId());

            Company company = companyRepository.findById(ctx.getCompanyId())
                    .orElseThrow(() -> new IllegalStateException("Company not found: " + ctx.getCompanyId()));
            User owner = userRepository.findById(ctx.getOwnerUserId())
                    .orElseThrow(() -> new IllegalStateException("Owner not found: " + ctx.getOwnerUserId()));

            String caseNumber = "HIRR-SAGA-" + LocalDate.now().getYear() + "-" + String.format("%06d", new Random().nextInt(999999));

            CompanyVerificationCase vCase = CompanyVerificationCase.builder()
                    .caseNumber(caseNumber)
                    .company(company)
                    .ownerUser(owner)
                    .status(VerificationCaseStatus.SUBMITTED)
                    .currentStage(VerificationStageType.COMPANY_INFORMATION)
                    .priority("MEDIUM")
                    .submittedAt(LocalDateTime.now())
                    .build();

            vCase = verificationCaseRepository.save(vCase);
            ctx.setVerificationCaseId(vCase.getId());
            ctx.setCaseNumber(caseNumber);

            return SagaStepResult.success(Map.of("caseNumber", caseNumber, "caseId", vCase.getId() != null ? vCase.getId() : 0L));
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaCompensationResult compensate(String sagaId, CompanyOnboardingContext ctx) {
            log.warn("[Saga: {}] Compensating Step 4: Cancelling verification case id: {}", sagaId, ctx.getVerificationCaseId());
            if (ctx.getVerificationCaseId() != null) {
                verificationCaseRepository.findById(ctx.getVerificationCaseId()).ifPresent(v -> {
                    v.setStatus(VerificationCaseStatus.CANCELLED);
                    verificationCaseRepository.save(v);
                });
            }
            return SagaCompensationResult.success();
        }
    }

    // ==========================================
    // STEP 5: PROVISION ONBOARDING & ENTITLEMENTS
    // ==========================================
    class ProvisionOnboardingAndEntitlementsStep implements SagaStep<CompanyOnboardingContext> {

        @Override
        public String getStepName() {
            return "PROVISION_ONBOARDING_AND_ENTITLEMENTS";
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaStepResult execute(String sagaId, CompanyOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 5: ProvisionOnboardingAndEntitlements for company {}", sagaId, ctx.getCompanyId());

            Company company = companyRepository.findById(ctx.getCompanyId())
                    .orElseThrow(() -> new IllegalStateException("Company not found: " + ctx.getCompanyId()));

            CompanyOnboarding onboarding = CompanyOnboarding.builder()
                    .company(company)
                    .profileCompleted(true)
                    .verificationCompleted(false)
                    .teamInvited(false)
                    .firstJobCreated(false)
                    .workflowConfigured(false)
                    .notificationsConfigured(false)
                    .progressPercentage(25)
                    .build();

            onboardingRepository.save(onboarding);

            return SagaStepResult.success(Map.of("onboardingProgress", 25));
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaCompensationResult compensate(String sagaId, CompanyOnboardingContext ctx) {
            log.warn("[Saga: {}] Compensating Step 5: Resetting onboarding record for company {}", sagaId, ctx.getCompanyId());
            if (ctx.getCompanyId() != null) {
                onboardingRepository.findByCompanyId(ctx.getCompanyId()).ifPresent(onboardingRepository::delete);
            }
            return SagaCompensationResult.success();
        }
    }

    // ==========================================
    // STEP 6: DISPATCH WELCOME COMMUNICATIONS (IRREVERSIBLE)
    // ==========================================
    class DispatchWelcomeCommunicationsStep implements SagaStep<CompanyOnboardingContext> {

        @Override
        public String getStepName() {
            return "DISPATCH_WELCOME_COMMUNICATIONS";
        }

        @Override
        public boolean isCompensatable() {
            // Irreversible side-effect: external communication cannot be unsent
            return false;
        }

        @Override
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public SagaStepResult execute(String sagaId, CompanyOnboardingContext ctx) {
            log.info("[Saga: {}] Executing Step 6: DispatchWelcomeCommunications to {}", sagaId, ctx.getWorkEmail());

            try {
                if (ctx.getOwnerUserId() != null) {
                    CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                            .userId(ctx.getOwnerUserId())
                            .type(NotificationType.COMPANY_REGISTRATION_RECEIVED)
                            .title("Company Onboarding Initiated")
                            .message("Your company onboarding for " + ctx.getLegalName() + " (Case: " + ctx.getCaseNumber() + ") is under verification.")
                            .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                            .relatedResourceId(ctx.getVerificationCaseId())
                            .idempotencyKey("saga:" + sagaId + ":welcome-notif")
                            .build();
                    notificationService.createNotification(cmd);
                }
                ctx.setEmailDispatched(true);
            } catch (Exception ex) {
                log.warn("[Saga: {}] Non-critical welcome notification dispatch failed: {}", sagaId, ex.getMessage());
            }

            return SagaStepResult.success(Map.of("communicationDispatched", true));
        }

        @Override
        public SagaCompensationResult compensate(String sagaId, CompanyOnboardingContext ctx) {
            // Non-compensatable: no-op compensation
            return SagaCompensationResult.success();
        }
    }
}

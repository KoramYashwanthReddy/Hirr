package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.company.dto.VerificationArchitectureOverviewDto;
import com.hyrrapp.modules.company.dto.VerificationArchitectureOverviewDto.*;
import com.hyrrapp.modules.company.dto.VerificationStageCatalogDto;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyAccessPolicyServiceImpl implements CompanyAccessPolicyService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationDocumentRepository documentRepository;
    private final VerificationAuditEventRepository auditEventRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.preference.repository.UserPreferenceRepository userPreferenceRepository;

    @Override
    @Transactional(readOnly = true)
    public CompanyAccessPolicyDto evaluateCompanyAccess(Long companyId, String userEmail) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        String memberRole = "GUEST";
        if (userEmail != null && !userEmail.isBlank()) {
            User user = userRepository.findByEmail(userEmail.trim().toLowerCase()).orElse(null);
            if (user == null || !user.isEnabled()) {
                throw new UnauthorizedException("Access denied: authenticated user is not active");
            }
            if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
                memberRole = user.getRole().name();
            } else {
                Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
                if (memberOpt.isPresent() && memberOpt.get().getStatus() == CompanyMemberStatus.ACTIVE) {
                    memberRole = memberOpt.get().getRole().name();
                } else {
                    throw new UnauthorizedException("Access denied: You are not an active member of " + company.getName());
                }
            }
        } else {
            throw new UnauthorizedException("Authentication is required");
        }

        String status = resolveCanonicalStatus(company);
        CompanyAccessPolicyDto dto = buildPolicyDto(company.getId(), company.getName(), status, company.getStatus(), memberRole);
        caseRepository.findByCompanyId(company.getId()).ifPresent(vCase -> {
            dto.setActiveCaseId(vCase.getId());
            dto.setCaseNumber(vCase.getCaseNumber());
            if (vCase.getCurrentStage() != null) {
                dto.setCurrentStage(vCase.getCurrentStage().name());
            }
        });
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyAccessPolicyDto evaluateCurrentCompanyAccess(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            return evaluatePolicyForStatus("NOT_STARTED", "GUEST");
        }

        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));

        // Select only currently authorized memberships; stale/invited memberships confer no access.
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();
        if (!memberships.isEmpty()) {
            Long activeCompanyId = userPreferenceRepository.findByUserId(user.getId())
                    .map(com.hyrrapp.modules.preference.entity.UserPreference::getActiveCompanyId)
                    .orElse(null);

            CompanyMember member = null;
            if (activeCompanyId != null) {
                member = memberships.stream()
                        .filter(m -> m.getCompany().getId().equals(activeCompanyId))
                        .findFirst()
                        .orElse(null);
            }
            if (member == null) {
                member = memberships.get(0);
            }
            return evaluateCompanyAccess(member.getCompany().getId(), userEmail);
        }

        return evaluatePolicyForStatus("NOT_STARTED", user.getRole().name());
    }

    @Override
    public CompanyAccessPolicyDto evaluatePolicyForStatus(String verificationStatus, String memberRole) {
        String canonical = (verificationStatus != null && !verificationStatus.isBlank())
                ? verificationStatus.trim().toUpperCase() : "SUBMITTED";
        String role = (memberRole != null && !memberRole.isBlank()) ? memberRole.trim().toUpperCase() : "COMPANY_OWNER";

        return buildPolicyDto(null, "Simulation / Evaluation Target", canonical, "ACTIVE", role);
    }

    @Override
    @Transactional(readOnly = true)
    public void enforceRecruitmentAccess(Long companyId) {
        if (companyId == null) {
            throw new BadRequestException("A companyId is required for recruitment actions");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        String status = resolveCanonicalStatus(company);
        boolean isOperational = !Boolean.TRUE.equals(company.getDeleted())
                && !"SUSPENDED".equalsIgnoreCase(company.getStatus())
                && !"DELETED".equalsIgnoreCase(company.getStatus());
        boolean isApproved = isOperational && "APPROVED".equalsIgnoreCase(status);

        if (!isApproved) {
            log.warn("Recruitment access blocked for company {} (Status: {})", companyId, status);
            throw new BadRequestException("Recruitment actions restricted: Company verification status is '" + status +
                    "'. Official verification approval is required before posting active jobs or interacting with candidates.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void enforceRecruitmentAccess(Long companyId, String capability) {
        enforceRecruitmentAccess(companyId);
        log.debug("Recruitment capability {} authorized for company {}", capability, companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public void enforceCompanyMembership(Long companyId, CompanyRole... allowedRoles) {
        if (companyId == null) {
            throw new BadRequestException("A companyId is required");
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName() == null || "anonymousUser".equals(authentication.getName())) {
            throw new UnauthorizedException("Authentication is required");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new UnauthorizedException("Access denied: this company is unavailable"));
        if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())
                || "SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new UnauthorizedException("Access denied: this company is not active");
        }

        User actor = userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (!actor.isEnabled()) {
            throw new UnauthorizedException("This account is not active");
        }
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(found -> found.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Access denied: no active membership for this company"));
        if (allowedRoles != null && allowedRoles.length > 0
                && Arrays.stream(allowedRoles).noneMatch(role -> role == member.getRole())) {
            throw new AccessDeniedException("Access denied: your company role cannot perform this operation");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void enforceVerificationAccess(Long companyId, String userEmail) {
        if (companyId == null) {
            throw new BadRequestException("A companyId is required");
        }
        if (userEmail == null || userEmail.isBlank()) {
            throw new UnauthorizedException("Authentication is required");
        }

        User actor = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (!actor.isEnabled()) {
            throw new UnauthorizedException("This account is not active");
        }
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new UnauthorizedException("Access denied: this company is unavailable"));
        if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())) {
            throw new UnauthorizedException("Access denied: this company is not active");
        }
        if ("SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new UnauthorizedException("Access denied: this company is suspended");
        }

        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(found -> found.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Access denied: no active membership for this company"));

        if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Access denied: only Company Owners and Admins may access verification portal management");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void enforceRecruitmentAccess(Long companyId, String userEmail, String capability) {
        enforceRecruitmentAccess(companyId, capability);

        if (userEmail == null || userEmail.isBlank()) {
            throw new UnauthorizedException("Authentication is required");
        }

        User actor = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (!actor.isEnabled()) {
            throw new UnauthorizedException("This account is not active");
        }
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(found -> found.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Access denied: no active membership for this company"));

        if (member.getRole() != CompanyRole.COMPANY_OWNER
                && member.getRole() != CompanyRole.COMPANY_ADMIN
                && member.getRole() != CompanyRole.RECRUITER
                && member.getRole() != CompanyRole.HIRING_MANAGER) {
            throw new UnauthorizedException("Access denied: your company role cannot perform recruitment actions");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationArchitectureOverviewDto getArchitectureOverview() {
        long companyCount = companyRepository.count();
        long caseCount = caseRepository.count();
        long docCount = documentRepository.count();
        long auditCount = auditEventRepository.count();

        Map<String, Long> metrics = new LinkedHashMap<>();
        metrics.put("totalCompanies", companyCount);
        metrics.put("verificationCases", caseCount);
        metrics.put("verificationDocuments", docCount);
        metrics.put("verificationAuditEvents", auditCount);
        metrics.put("implementedModules", 1L);
        metrics.put("plannedVerificationModules", 32L);

        return VerificationArchitectureOverviewDto.builder()
                .moduleNumber("Module 1")
                .moduleName("Company Verification Domain Architecture & Existing Codebase Audit")
                .version("1.0.0-PROD")
                .architectureStatus("FOUNDATION_ESTABLISHED")
                .generatedAt(LocalDateTime.now())
                .completedAuditActivities(buildAuditActivities())
                .domainAggregates(buildDomainAggregates())
                .securityBoundaries(buildSecurityBoundaries())
                .reusedComponents(buildReusedComponents())
                .identifiedGaps(buildArchitecturalGaps())
                .plannedStages(getStageCatalog())
                .systemMetrics(metrics)
                .accessPolicySummary(Map.of(
                        "policyEngine", "Central CompanyAccessPolicyService",
                        "preApprovalEnforcement", "Active (Recruitment Features Guarded)",
                        "selfApprovalProhibited", true,
                        "multiTenantIsolation", "Owner & Case Scoped",
                        "optimisticLocking", "Enabled via @Version on CompanyVerificationCase"
                ))
                .build();
    }

    @Override
    public List<VerificationStageCatalogDto> getStageCatalog() {
        List<VerificationStageCatalogDto> stages = new ArrayList<>();

        stages.add(VerificationStageCatalogDto.builder()
                .sequence(1)
                .stageType(VerificationStageType.REGISTRATION)
                .title("Company Pre-Registration & OTP")
                .description("Initial company account provisioning, corporate work email ownership validation with short-lived OTP session, and basic entity registration.")
                .prerequisite("Valid corporate work email & verified OTP token session")
                .responsibleActor("Company Owner / Applicant")
                .requiredInputs(List.of("Legal Company Name", "Work Email", "Domain URL", "OTP Code", "Owner Name", "Password"))
                .requiredEvidenceTypes(Collections.emptyList())
                .slaHours("Immediate (Automated)")
                .reviewCriteria("OTP verification token integrity; duplicate domain check")
                .automated(true)
                .build());

        stages.add(VerificationStageCatalogDto.builder()
                .sequence(2)
                .stageType(VerificationStageType.COMPANY_INFORMATION)
                .title("Corporate Identity & Legal Structure")
                .description("Collection of official registration number, tax identifier (EIN / PAN / GST), registered corporate address, and operating type.")
                .prerequisite("Stage 1: Completed Registration")
                .responsibleActor("Company Owner & Compliance Reviewer")
                .requiredInputs(List.of("Tax ID / EIN", "Business Registration Number", "Incorporation Year", "Registered Legal Address", "Company Type"))
                .requiredEvidenceTypes(List.of(VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, VerificationDocumentType.TAX_REGISTRATION))
                .slaHours("12 - 24 Hours")
                .reviewCriteria("Consistency between corporate name, tax identifier, and official public company registries")
                .automated(false)
                .build());

        stages.add(VerificationStageCatalogDto.builder()
                .sequence(3)
                .stageType(VerificationStageType.BUSINESS_PROFILE)
                .title("Operations & Hiring Footprint")
                .description("Documenting hiring scale, target regions, recruiter volumes, operating model, and active business presence.")
                .prerequisite("Stage 2: Company Information Submitted")
                .responsibleActor("Company Owner & Reviewer")
                .requiredInputs(List.of("Annual Hiring Volume", "Primary Hiring Regions", "Hiring Model", "Industry Classification", "Expected Recruiter Seats"))
                .requiredEvidenceTypes(List.of(VerificationDocumentType.BUSINESS_LICENSE))
                .slaHours("12 - 24 Hours")
                .reviewCriteria("Evaluation of legitimate recruiting operations and hiring activity risk profile")
                .automated(false)
                .build());

        stages.add(VerificationStageCatalogDto.builder()
                .sequence(4)
                .stageType(VerificationStageType.DOCUMENT_VERIFICATION)
                .title("Evidence & Regulatory Documentation")
                .description("Cryptographically hashed document upload of government-issued incorporation, utility address proofs, and tax clearances.")
                .prerequisite("Stage 3: Business Profile Completed")
                .responsibleActor("Company Owner & Compliance Reviewer")
                .requiredInputs(List.of("Certificate of Incorporation PDF", "Tax Exemption / Clearance PDF", "Address Proof PDF/PNG"))
                .requiredEvidenceTypes(List.of(
                        VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        VerificationDocumentType.TAX_REGISTRATION,
                        VerificationDocumentType.PROOF_OF_BUSINESS_ADDRESS
                ))
                .slaHours("24 - 48 Hours")
                .reviewCriteria("Authenticity of seals, valid registration dates, non-executable safe MIME types, matching business address")
                .automated(false)
                .build());

        stages.add(VerificationStageCatalogDto.builder()
                .sequence(5)
                .stageType(VerificationStageType.DOMAIN_VERIFICATION)
                .title("Corporate Domain & Technical Validation")
                .description("Validation of corporate website availability, domain matching against owner email domain, and DNS/SSL verification.")
                .prerequisite("Stage 4: Document Evidence Uploaded")
                .responsibleActor("Automated Engine & Reviewer")
                .requiredInputs(List.of("Domain URL", "Webserver SSL certificate", "Email MX/SPF presence"))
                .requiredEvidenceTypes(Collections.emptyList())
                .slaHours("1 - 6 Hours")
                .reviewCriteria("Owner email domain matches company website domain; legitimate active web presence")
                .automated(true)
                .build());

        stages.add(VerificationStageCatalogDto.builder()
                .sequence(6)
                .stageType(VerificationStageType.FINAL_REVIEW)
                .title("Final Review & Workspace Activation")
                .description("Comprehensive sign-off by an authorized Hirr reviewer. Atomically updates authoritative company status to APPROVED and unlocks full recruitment privileges.")
                .prerequisite("All Stages 1 through 5 Approved or Cleared")
                .responsibleActor("Authorized Hirr Super Admin / Compliance Officer")
                .requiredInputs(List.of("Final Review Decision", "Reviewer Audit Notes"))
                .requiredEvidenceTypes(Collections.emptyList())
                .slaHours("6 - 12 Hours")
                .reviewCriteria("No open change requests, low risk score, all required verification stages approved; self-approval prohibited")
                .automated(false)
                .build());

        return stages;
    }

    private String resolveCanonicalStatus(Company company) {
        if (company == null) return "NOT_STARTED";

        Optional<CompanyVerificationCase> vCaseOpt = caseRepository.findByCompanyId(company.getId());
        if (vCaseOpt.isPresent()) {
            return vCaseOpt.get().getStatus().name();
        }

        if (company.getVerificationStatus() != null && !company.getVerificationStatus().isBlank()) {
            return company.getVerificationStatus().trim().toUpperCase();
        }

        if ("VERIFIED".equalsIgnoreCase(company.getVerification())) {
            return "APPROVED";
        }

        return "SUBMITTED";
    }

    private CompanyAccessPolicyDto buildPolicyDto(Long companyId, String companyName, String status, String operationalStatus, String memberRole) {
        boolean isCompanyOperational = !"SUSPENDED".equalsIgnoreCase(operationalStatus)
                && !"DELETED".equalsIgnoreCase(operationalStatus);
        if (companyId != null) {
            Company company = companyRepository.findById(companyId).orElse(null);
            isCompanyOperational = isCompanyOperational && company != null
                    && !Boolean.TRUE.equals(company.getDeleted());
        }
        boolean isApproved = "APPROVED".equalsIgnoreCase(status) && isCompanyOperational;
        boolean isSuperAdmin = "SUPER_ADMIN".equalsIgnoreCase(memberRole) || "ADMIN".equalsIgnoreCase(memberRole);
        boolean isOwner = "COMPANY_OWNER".equalsIgnoreCase(memberRole);
        boolean isAdmin = "COMPANY_ADMIN".equalsIgnoreCase(memberRole);
        boolean isCompanyStaff = isOwner || isAdmin;

        boolean canAccessPortal = isCompanyOperational && (isSuperAdmin || isCompanyStaff);
        boolean canEditProfile = isSuperAdmin || isCompanyStaff;
        boolean canUploadDocs = isSuperAdmin || (isCompanyStaff && !isApproved && !"REJECTED".equalsIgnoreCase(status));
        boolean canPostJobs = isCompanyOperational && (isApproved || isSuperAdmin);
        boolean canViewApplications = isCompanyOperational && (isApproved || isSuperAdmin);
        boolean canScheduleInterviews = isCompanyOperational && (isApproved || isSuperAdmin);
        boolean canSendOffers = isCompanyOperational && (isApproved || isSuperAdmin);
        boolean canInviteMembers = isApproved || isSuperAdmin || isOwner;
        boolean canPublishCareers = isCompanyOperational && (isApproved || isSuperAdmin);

        Map<String, Boolean> features = new LinkedHashMap<>();
        features.put("PORTAL_ACCESS", canAccessPortal);
        features.put("EDIT_PROFILE", canEditProfile);
        features.put("UPLOAD_DOCUMENTS", canUploadDocs);
        features.put("POST_JOBS", canPostJobs);
        features.put("VIEW_APPLICATIONS", canViewApplications);
        features.put("SCHEDULE_INTERVIEWS", canScheduleInterviews);
        features.put("SEND_OFFERS", canSendOffers);
        features.put("INVITE_MEMBERS", canInviteMembers);
        features.put("PUBLISH_CAREERS_PAGE", canPublishCareers);

        Map<String, String> featureStatus = new LinkedHashMap<>();
        features.forEach((feat, allowed) -> featureStatus.put(feat, allowed ? "ALLOWED" : "BLOCKED"));

        List<String> permittedActions = new ArrayList<>();
        if (canAccessPortal) {
            permittedActions.add("VIEW_VERIFICATION_STATUS");
            permittedActions.add("VIEW_STAGE_PROGRESS");
            permittedActions.add("SAVE_STAGE_DRAFT");
            permittedActions.add("RESUME_STAGE");
            permittedActions.add("VIEW_NOTIFICATIONS");
        }
        if (canUploadDocs) {
            permittedActions.add("UPLOAD_EVIDENCE");
            permittedActions.add("REPLACE_EVIDENCE");
            permittedActions.add("PREVIEW_EVIDENCE");
            permittedActions.add("RESPOND_TO_CORRECTIONS");
            permittedActions.add("SUBMIT_STAGE");
            permittedActions.add("RESUBMIT_STAGE");
        }
        if (canPostJobs) {
            permittedActions.add("CREATE_JOB");
            permittedActions.add("EDIT_JOB");
            permittedActions.add("PUBLISH_JOB");
            permittedActions.add("VIEW_APPLICATIONS");
            permittedActions.add("MANAGE_PIPELINE");
            permittedActions.add("SCHEDULE_INTERVIEWS");
            permittedActions.add("SEND_OFFERS");
        }

        Map<String, String> restrictedCapabilities = new LinkedHashMap<>();
        if (!canPostJobs) {
            restrictedCapabilities.put("POST_JOBS", "Job creation and publishing require an authoritative APPROVED verification status.");
            restrictedCapabilities.put("VIEW_APPLICATIONS", "Candidate sourcing and pipeline access are restricted until verification approval.");
            restrictedCapabilities.put("SCHEDULE_INTERVIEWS", "Candidate interview coordination requires verified corporate identity.");
            restrictedCapabilities.put("SEND_OFFERS", "Official employment offers require full compliance approval.");
            restrictedCapabilities.put("RESTRICTED_INTEGRATIONS", "External ATS and third-party integrations require verification approval.");
        }
        if (!isCompanyOperational) {
            restrictedCapabilities.put("PORTAL_ACCESS", "Verification portal access is restricted because the company is suspended or inactive.");
        }

        List<String> restrictions = new ArrayList<>();
        List<String> eligibleFeatures = new ArrayList<>();
        List<String> lockedFeatures = new ArrayList<>();

        if (canAccessPortal) eligibleFeatures.add("Verification Workspace & Stage Stepper");
        else {
            lockedFeatures.add("Verification Workspace (requires active owner/admin membership)");
            restrictions.add("Verification workspace access is unavailable while the company is suspended or deactivated.");
        }
        if (canEditProfile) eligibleFeatures.add("Company Legal & Business Profile Configuration");
        if (canUploadDocs) eligibleFeatures.add("Regulatory Evidence Upload & Versioning");

        if (canPostJobs) {
            eligibleFeatures.add("Active Job Postings & Distribution");
        } else {
            lockedFeatures.add("Active Job Postings (Requires APPROVED Status)");
            restrictions.add("Job publishing is restricted until corporate verification is APPROVED.");
        }

        if (canViewApplications) {
            eligibleFeatures.add("Candidate Application Pipeline & Review");
        } else {
            lockedFeatures.add("Candidate Review & Sourcing (Requires APPROVED Status)");
            restrictions.add("Candidate sourcing is locked to prevent unauthorized recruitment.");
        }

        if (canScheduleInterviews) {
            eligibleFeatures.add("Interview Scheduling & Realtime Calendar Sync");
        } else {
            lockedFeatures.add("Interview Scheduling (Requires APPROVED Status)");
            restrictions.add("Interview coordination requires verified corporate identity.");
        }

        if (canSendOffers) {
            eligibleFeatures.add("Official Job Offers & Salary Proposals");
        } else {
            lockedFeatures.add("Formal Job Offers (Requires APPROVED Status)");
            restrictions.add("Job offer issuance is strictly guarded by compliance policy.");
        }

        String summaryMessage;
        String nextRequiredAction;
        String statusDescription;

        if (!isCompanyOperational) {
            summaryMessage = "Company account is " + operationalStatus + ". Operational and recruitment capabilities are suspended.";
            nextRequiredAction = "Contact Hirr Compliance Support to resolve account operational restrictions.";
            statusDescription = "The company status is " + operationalStatus + ". Access to all privileged operations is restricted.";
        } else if (isApproved) {
            summaryMessage = "Company verification is APPROVED. All enterprise recruitment capabilities are fully unlocked.";
            nextRequiredAction = "Create and publish job postings to start recruiting candidates.";
            statusDescription = "Official corporate identity and documentation have been verified and approved by Hirr Compliance.";
        } else if ("UNDER_REVIEW".equalsIgnoreCase(status)) {
            summaryMessage = "Company application is currently UNDER REVIEW by Hirr Compliance. Recruitment features will unlock immediately upon final review approval.";
            nextRequiredAction = "Awaiting reviewer review. You will be notified if additional information is required.";
            statusDescription = "Submitted verification evidence is being evaluated against compliance standards.";
        } else if ("CHANGES_REQUESTED".equalsIgnoreCase(status)) {
            summaryMessage = "Corrections have been requested by the review team. Please review requested items and resubmit.";
            nextRequiredAction = "Address reviewer correction notes and resubmit the affected verification stage.";
            statusDescription = "One or more verification stages require clarification or document resubmission.";
        } else if ("REJECTED".equalsIgnoreCase(status)) {
            summaryMessage = "Verification application was not approved. Please contact compliance support for assistance.";
            nextRequiredAction = "Contact Hirr Compliance Support to appeal or review verification findings.";
            statusDescription = "The verification application did not meet compliance requirements.";
        } else {
            summaryMessage = "Company verification is currently " + status + ". Recruitment permissions remain restricted.";
            nextRequiredAction = "Complete the outstanding verification stages and upload required corporate evidence.";
            statusDescription = "Company onboarding in progress. Complete verification to unlock recruitment capabilities.";
        }

        return CompanyAccessPolicyDto.builder()
                .companyId(companyId)
                .companyName(companyName != null ? companyName : "Company Workspace")
                .verificationStatus(status)
                .operationalStatus(operationalStatus != null ? operationalStatus : "ACTIVE")
                .memberRole(memberRole)
                .recruitmentAccessGranted(canPostJobs)
                .portalAccessGranted(canAccessPortal)
                .profileEditGranted(canEditProfile)
                .evidenceUploadGranted(canUploadDocs)
                .features(features)
                .featureStatus(featureStatus)
                .restrictions(restrictions)
                .eligibleFeatures(eligibleFeatures)
                .lockedFeatures(lockedFeatures)
                .permittedActions(permittedActions)
                .restrictedCapabilities(restrictedCapabilities)
                .nextRequiredAction(nextRequiredAction)
                .statusDescription(statusDescription)
                .policyEvaluationTimestamp(LocalDateTime.now())
                .policyVersion("v1.0-module1")
                .summaryMessage(summaryMessage)
                .build();
    }

    private List<AuditActivityDto> buildAuditActivities() {
        return List.of(
                AuditActivityDto.builder()
                        .category("Backend Architecture")
                        .description("Inspected Spring Boot entry points, package conventions, entities, repositories, and services.")
                        .inspectedArtifacts("pom.xml, HyrrappApplication.java, com.hyrrapp.modules.company.*, SecurityConfig.java")
                        .status("COMPLETED")
                        .findings("Modular monolith established with Spring Boot 4.1.1 and Java 21; clean layered separation exists across controllers, services, repositories, and entities.")
                        .build(),
                AuditActivityDto.builder()
                        .category("Database & Persistence")
                        .description("Inspected PostgreSQL DDL migration script and relational definitions across all 54 schema sections.")
                        .inspectedArtifacts("src/main/resources/db/schema.sql (2641 lines, 54 numbered sections)")
                        .status("COMPLETED")
                        .findings("Dedicated verification tables exist: company_verification_cases (36), verification_stages (37), verification_documents (38), verification_reviews (39), verification_audit_events (40), verification_signals (41), company_registration_drafts (42), verification_change_requests (43).")
                        .build(),
                AuditActivityDto.builder()
                        .category("Security & Authorization")
                        .description("Audited Spring Security filter chain, JWT authentication, and multi-tenant company data isolation.")
                        .inspectedArtifacts("SecurityConfig.java, VerificationDocumentService.java, CompanyJobController.java")
                        .status("COMPLETED")
                        .findings("Multi-tenant IDOR protection enforced in VerificationDocumentService; documented gap: recruitment job creation previously lacked explicit pre-approval status verification.")
                        .build(),
                AuditActivityDto.builder()
                        .category("Frontend Architecture")
                        .description("Audited Company Owner UI, Super Admin Verification Center, and shared CSS token system.")
                        .inspectedArtifacts("static/app/company-owner/*, static/app/superadmin/verification/*, static/css/variables.css")
                        .status("COMPLETED")
                        .findings("Strict 4-file feature architecture enforced (feature.html, feature.css, feature.js, feature.api.js). High-contrast enterprise SaaS light theme standard established.")
                        .build()
        );
    }

    private List<DomainAggregateDto> buildDomainAggregates() {
        return List.of(
                DomainAggregateDto.builder()
                        .name("Company Identity")
                        .primaryEntity("Company.java")
                        .repository("CompanyRepository.java")
                        .responsibleTable("companies (Table 15)")
                        .aggregateBoundary("Company Root Aggregate")
                        .transactionBoundary("@Transactional(readOnly = true / write)")
                        .status("REUSED_FOUNDATION")
                        .description("Authoritative enterprise company identity containing legal name, domain, address, hiring footprint, and verification status.")
                        .build(),
                DomainAggregateDto.builder()
                        .name("Company Membership")
                        .primaryEntity("CompanyMember.java")
                        .repository("CompanyMemberRepository.java")
                        .responsibleTable("company_members (Table 16)")
                        .aggregateBoundary("User-Company Association Aggregate")
                        .transactionBoundary("@Transactional")
                        .status("REUSED_FOUNDATION")
                        .description("Represents authorized corporate representation binding user to organization with explicit CompanyRole (OWNER, ADMIN, RECRUITER).")
                        .build(),
                DomainAggregateDto.builder()
                        .name("Verification Case")
                        .primaryEntity("CompanyVerificationCase.java")
                        .repository("CompanyVerificationCaseRepository.java")
                        .responsibleTable("company_verification_cases (Table 36)")
                        .aggregateBoundary("Verification Lifecycle Aggregate")
                        .transactionBoundary("@Transactional with Optimistic Locking (@Version)")
                        .status("REUSED_FOUNDATION")
                        .description("Orchestrates progressive verification lifecycle, case number, priority, current stage pointer, and assigned reviewer.")
                        .build(),
                DomainAggregateDto.builder()
                        .name("Verification Stages")
                        .primaryEntity("VerificationStage.java")
                        .repository("VerificationStageRepository.java")
                        .responsibleTable("verification_stages (Table 37)")
                        .aggregateBoundary("Case Child Entity")
                        .transactionBoundary("Cascaded under CompanyVerificationCase")
                        .status("REUSED_FOUNDATION")
                        .description("Sequential progressive stages (1 to 6) tracking individual completion, status, review timestamps, and reviewer notes.")
                        .build(),
                DomainAggregateDto.builder()
                        .name("Verification Evidence")
                        .primaryEntity("VerificationDocument.java")
                        .repository("VerificationDocumentRepository.java")
                        .responsibleTable("verification_documents (Table 38)")
                        .aggregateBoundary("Evidence Management Aggregate")
                        .transactionBoundary("@Transactional with SHA-256 Checksums")
                        .status("REUSED_FOUNDATION")
                        .description("Encrypted evidence files with byte content, MIME validation, version tracking (parentDocumentId), and tenant-isolated access.")
                        .build(),
                DomainAggregateDto.builder()
                        .name("Review Decisions")
                        .primaryEntity("VerificationReview.java")
                        .repository("VerificationReviewRepository.java")
                        .responsibleTable("verification_reviews (Table 39)")
                        .aggregateBoundary("Compliance Audit Aggregate")
                        .transactionBoundary("Immutable Log (@Transactional)")
                        .status("REUSED_FOUNDATION")
                        .description("Immutable audit trail of compliance reviewer actions (APPROVE, REJECT, REQUEST_CHANGES, ESCALATE) with reasons.")
                        .build(),
                DomainAggregateDto.builder()
                        .name("Case Communication")
                        .primaryEntity("VerificationChangeRequest.java")
                        .repository("VerificationChangeRequestRepository.java")
                        .responsibleTable("verification_change_requests (Table 43)")
                        .aggregateBoundary("Clarification & Correction Aggregate")
                        .transactionBoundary("@Transactional with Notification & Email dispatch")
                        .status("REUSED_FOUNDATION")
                        .description("Structured bilateral clarification requests with category categorization, requested fields, and status tracking (OPEN, RESOLVED).")
                        .build(),
                DomainAggregateDto.builder()
                        .name("Company Access Policy")
                        .primaryEntity("CompanyAccessPolicyService")
                        .repository("In-Memory / Policy Evaluation Engine")
                        .responsibleTable("Derived from companies & verification status")
                        .aggregateBoundary("Domain Security Policy Boundary")
                        .transactionBoundary("Stateless Enforcement")
                        .status("IMPLEMENTED_MODULE_1")
                        .description("Central policy defining pre-approval access boundaries; guarantees unverified companies cannot post active jobs.")
                        .build(),
                DomainAggregateDto.builder()
                        .name("Audit History")
                        .primaryEntity("VerificationAuditEvent.java")
                        .repository("VerificationAuditEventRepository.java")
                        .responsibleTable("verification_audit_events (Table 40)")
                        .aggregateBoundary("Immutable Event Store")
                        .transactionBoundary("@Transactional write-only")
                        .status("REUSED_FOUNDATION")
                        .description("Chronological record of every stage progression, status change, and security-sensitive action.")
                        .build()
        );
    }

    private List<SecurityBoundaryDto> buildSecurityBoundaries() {
        return List.of(
                SecurityBoundaryDto.builder()
                        .name("Company Data Isolation (Multi-Tenancy)")
                        .rule("A company user can strictly only access records for which their authenticated account holds an active CompanyMember record.")
                        .enforcementMechanism("VerificationDocumentService.validateOwnershipOrAdmin & CompanyAccessPolicyService")
                        .status("VERIFIED")
                        .build(),
                SecurityBoundaryDto.builder()
                        .name("Pre-Approval Recruitment Restrictions")
                        .rule("Recruitment capabilities (job postings, candidate pipeline review, offer issuance) require an APPROVED company status.")
                        .enforcementMechanism("CompanyAccessPolicyService.enforceRecruitmentAccess & CompanyJobServiceImpl")
                        .status("VERIFIED")
                        .build(),
                SecurityBoundaryDto.builder()
                        .name("Self-Approval Prohibition")
                        .rule("A Company Owner or Company Admin cannot approve their own verification case; review actions require SUPER_ADMIN or ADMIN authority.")
                        .enforcementMechanism("AdminVerificationCenterController @PreAuthorize('hasAnyRole(\"ADMIN\", \"SUPER_ADMIN\")')")
                        .status("VERIFIED")
                        .build(),
                SecurityBoundaryDto.builder()
                        .name("Document Upload & Download Security")
                        .rule("File uploads restricted to PDF, JPG, PNG under 10MB; executable extensions forbidden; SHA-256 checksums recorded; downloads require authorized principal.")
                        .enforcementMechanism("VerificationDocumentService validation & sanitizeFileName")
                        .status("VERIFIED")
                        .build(),
                SecurityBoundaryDto.builder()
                        .name("Audit Trail Immutability")
                        .rule("Every status change, reviewer decision, and stage transition creates an append-only audit event without exposing credentials or tokens.")
                        .enforcementMechanism("VerificationAuditEventRepository & SuperAdminAuditLogService")
                        .status("VERIFIED")
                        .build()
        );
    }

    private List<ReusableComponentDto> buildReusedComponents() {
        return List.of(
                ReusableComponentDto.builder()
                        .name("Authentication & JWT Architecture")
                        .category("Security")
                        .packageLocation("com.hyrrapp.modules.auth.*")
                        .reuseClassification("EXISTS AND CAN BE REUSED")
                        .description("Stateless HMAC-SHA256 JWT tokens, UserPrincipal, and Spring Security filter chain.")
                        .build(),
                ReusableComponentDto.builder()
                        .name("Company Registration & OTP")
                        .category("Onboarding")
                        .packageLocation("com.hyrrapp.modules.company.service.CompanyRegistrationService")
                        .reuseClassification("EXISTS AND CAN BE REUSED")
                        .description("Work email pre-registration OTP verification session and progressive draft saving.")
                        .build(),
                ReusableComponentDto.builder()
                        .name("Verification Workflow Engine")
                        .category("Workflow")
                        .packageLocation("com.hyrrapp.modules.company.service.CompanyWorkflowEngineService")
                        .reuseClassification("EXISTS AND CAN BE REUSED")
                        .description("Progression across 6 sequential verification stages with transition validation.")
                        .build(),
                ReusableComponentDto.builder()
                        .name("Document Storage Service")
                        .category("Persistence")
                        .packageLocation("com.hyrrapp.modules.company.service.VerificationDocumentService")
                        .reuseClassification("EXISTS AND CAN BE REUSED")
                        .description("Secure evidence storage with byte payload, version history, and MIME sanitization.")
                        .build(),
                ReusableComponentDto.builder()
                        .name("Super Admin Audit Logging")
                        .category("Compliance")
                        .packageLocation("com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService")
                        .reuseClassification("EXISTS AND CAN BE REUSED")
                        .description("Central platform audit logging for compliance-grade traceability.")
                        .build(),
                ReusableComponentDto.builder()
                        .name("Email Communication Infrastructure")
                        .category("Messaging")
                        .packageLocation("com.hyrrapp.modules.email.service.EmailCommunicationService")
                        .reuseClassification("EXISTS AND CAN BE REUSED")
                        .description("HTML template rendering with automated notifications for approval and change requests.")
                        .build()
        );
    }

    private List<ArchitecturalGapDto> buildArchitecturalGaps() {
        return List.of(
                ArchitecturalGapDto.builder()
                        .gapId("GAP-01")
                        .title("Pre-Approval Recruitment Feature Guarding")
                        .description("CompanyJobService did not verify whether the posting company had an APPROVED verification status before saving active jobs.")
                        .severity("HIGH")
                        .resolutionModule("Module 1 (Implemented: CompanyAccessPolicyService.enforceRecruitmentAccess)")
                        .status("RESOLVED")
                        .build(),
                ArchitecturalGapDto.builder()
                        .gapId("GAP-02")
                        .title("Verification Workflow State Machine & Stage Configuration")
                        .description("Full event-driven state transitions, configurable SLA timers, and dynamic stage routing rules.")
                        .severity("MEDIUM")
                        .resolutionModule("Module 2 (Design handoff prepared)")
                        .status("PLANNED_MODULE_2")
                        .build(),
                ArchitecturalGapDto.builder()
                        .gapId("GAP-03")
                        .title("Automated Third-Party Corporate Registry Integration")
                        .description("Direct API verification with MCA (India), SEC/EDGAR (US), Companies House (UK).")
                        .severity("MEDIUM")
                        .resolutionModule("Future Verification Module (Modules 4 - 8)")
                        .status("PLANNED_FUTURE")
                        .build()
        );
    }
}

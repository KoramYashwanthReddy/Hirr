package com.hyrrapp.modules.user.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.user.dto.lifecycle.*;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.UserDataLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserDataLifecycleServiceImpl implements UserDataLifecycleService {

    private final UserRepository userRepository;
    private final UserConsentRepository userConsentRepository;
    private final UserConsentHistoryRepository userConsentHistoryRepository;
    private final UserDataExportRequestRepository dataExportRequestRepository;
    private final UserDeletionRequestRepository deletionRequestRepository;
    private final UserCorrectionRequestRepository correctionRequestRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserProfileJsonStore userProfileRepository;
    private final UserProfilePrivacyRepository userProfilePrivacyRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserEducationRepository userEducationRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserProjectRepository userProjectRepository;
    private final UserCertificationRepository userCertificationRepository;
    private final UserHonorRepository userHonorRepository;
    private final UserCauseRepository userCauseRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final UserJobPreferencesJsonStore userJobPreferenceRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenBlacklistService tokenBlacklistService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService auditLogService;

    private static final String APP_VERSION = "2.4.0";
    private static final String CURRENT_POLICY_VERSION = "2026.1";

    // =========================================================================
    // 1. CONSENT MANAGEMENT
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<ConsentPreferenceDto> getConsents(Long userId) {
        User user = findUserById(userId);
        List<UserConsent> existingConsents = userConsentRepository.findByUserId(userId);
        Map<ConsentType, UserConsent> consentMap = existingConsents.stream()
                .collect(Collectors.toMap(UserConsent::getConsentType, c -> c));

        List<ConsentPreferenceDto> result = new ArrayList<>();
        for (ConsentType type : ConsentType.values()) {
            UserConsent existing = consentMap.get(type);
            String status = existing != null ? existing.getStatus().name() :
                    (type.isMandatory() ? ConsentStatus.GRANTED.name() : ConsentStatus.WITHDRAWN.name());
            String policyVer = existing != null ? existing.getPolicyVersion() : CURRENT_POLICY_VERSION;
            LocalDateTime updatedAt = existing != null ? existing.getUpdatedAt() : user.getCreatedAt();

            result.add(ConsentPreferenceDto.builder()
                    .consentType(type.name())
                    .displayName(type.getDisplayName())
                    .description(type.getDescription())
                    .mandatory(type.isMandatory())
                    .withdrawable(type.isWithdrawable())
                    .status(status)
                    .policyVersion(policyVer)
                    .updatedAt(updatedAt)
                    .build());
        }
        return result;
    }

    @Override
    @Transactional
    public List<ConsentPreferenceDto> updateConsents(Long userId, UpdateConsentRequest request, String ipAddress, String userAgent) {
        User user = findUserById(userId);

        if (request.getPreferences() == null || request.getPreferences().isEmpty()) {
            throw new BadRequestException("No consent preferences provided for update.");
        }

        for (UpdateConsentRequest.ConsentItem item : request.getPreferences()) {
            ConsentType type;
            try {
                type = ConsentType.valueOf(item.getConsentType().trim().toUpperCase());
            } catch (IllegalArgumentException | NullPointerException e) {
                throw new BadRequestException("Unsupported consent category: " + item.getConsentType());
            }

            if (type.isMandatory() && !item.isGranted()) {
                throw new BadRequestException("Mandatory consent cannot be withdrawn while retaining an active account: " + type.getDisplayName());
            }

            ConsentStatus newStatus = item.isGranted() ? ConsentStatus.GRANTED : ConsentStatus.WITHDRAWN;
            String version = item.getPolicyVersion() != null && !item.getPolicyVersion().isBlank()
                    ? item.getPolicyVersion().trim() : CURRENT_POLICY_VERSION;

            Optional<UserConsent> existingOpt = userConsentRepository.findByUserIdAndConsentType(userId, type);
            if (existingOpt.isPresent()) {
                UserConsent existing = existingOpt.get();
                boolean changed = existing.getStatus() != newStatus;
                existing.setStatus(newStatus);
                existing.setPolicyVersion(version);
                userConsentRepository.save(existing);

                if (changed) {
                    recordConsentHistory(user, type, newStatus.name(), version, ipAddress, userAgent);
                }
            } else {
                UserConsent newConsent = UserConsent.builder()
                        .user(user)
                        .consentType(type)
                        .status(newStatus)
                        .policyVersion(version)
                        .build();
                userConsentRepository.save(newConsent);
                recordConsentHistory(user, type, newStatus.name(), version, ipAddress, userAgent);
            }
        }

        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        userId,
                        user.getEmail(),
                        userId,
                        user.getEmail(),
                        "USER_CONSENT_UPDATED",
                        "Updated consent preferences for " + (request.getPreferences() != null ? request.getPreferences().size() : 0) + " items"
                );
            } catch (Exception ex) {
                log.warn("Failed to log consent audit: {}", ex.getMessage());
            }
        }

        log.info("Updated consent preferences for user ID: {}", userId);
        return getConsents(userId);
    }

    private void recordConsentHistory(User user, ConsentType type, String action, String version, String ipAddress, String userAgent) {
        UserConsentHistory history = UserConsentHistory.builder()
                .user(user)
                .consentType(type)
                .action(action)
                .policyVersion(version)
                .source("WEB_SETTINGS")
                .ipAddress(ipAddress)
                .userAgent(userAgent != null && userAgent.length() > 255 ? userAgent.substring(0, 255) : userAgent)
                .build();
        userConsentHistoryRepository.save(history);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsentHistoryDto> getConsentHistory(Long userId) {
        findUserById(userId);
        return userConsentHistoryRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(h -> ConsentHistoryDto.builder()
                        .id(h.getId())
                        .consentType(h.getConsentType().name())
                        .action(h.getAction())
                        .policyVersion(h.getPolicyVersion())
                        .source(h.getSource())
                        .createdAt(h.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    // =========================================================================
    // 2. DATA INVENTORY
    // =========================================================================

    @Override
    public DataInventoryDto.InventoryListResponse getDataInventory(Long userId) {
        List<DataInventoryDto> list = List.of(
                DataInventoryDto.builder()
                        .categoryName("Account Identity")
                        .description("Authentication profile, names, email, and global role")
                        .storageLocation("PostgreSQL (users table)")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime + 14-day deletion grace period")
                        .lifecycleOwner("Authentication / User Domain")
                        .dependencyImpact("None on external entities")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Personal Profile & Bio")
                        .description("Headline, summary, location, website, and personal contact details")
                        .storageLocation("PostgreSQL (users.profile_data JSONB)")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime")
                        .lifecycleOwner("User Profile Domain")
                        .dependencyImpact("None")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Employment & Career History")
                        .description("Past work experiences, positions, companies, and date ranges")
                        .storageLocation("PostgreSQL (user_experiences table)")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime")
                        .lifecycleOwner("Career History Domain")
                        .dependencyImpact("None")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Education & Degrees")
                        .description("Academic degrees, fields of study, institutions, and grades")
                        .storageLocation("PostgreSQL (user_educations table)")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime")
                        .lifecycleOwner("Education Domain")
                        .dependencyImpact("None")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Skills & Competencies")
                        .description("User technical, behavioral, and primary skills")
                        .storageLocation("PostgreSQL (user_skills, skills tables)")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime")
                        .lifecycleOwner("Skills Domain")
                        .dependencyImpact("None")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Projects & Portfolios")
                        .description("Personal and professional projects, repositories, and URLs")
                        .storageLocation("PostgreSQL (user_projects table)")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime")
                        .lifecycleOwner("Portfolio Domain")
                        .dependencyImpact("None")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Certifications & Honors")
                        .description("Licenses, certifications, awards, and recognitions")
                        .storageLocation("PostgreSQL (user_certifications, user_honors tables)")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime")
                        .lifecycleOwner("Credentials Domain")
                        .dependencyImpact("None")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Resumes & Documents Metadata")
                        .description("Uploaded resume metadata, category, mime-type, and timestamps")
                        .storageLocation("PostgreSQL (user_documents table) / Secure File Store")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime or until deleted by user")
                        .lifecycleOwner("Document Store Domain")
                        .dependencyImpact("Raw disk storage paths strictly excluded for security")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Job Search & Career Preferences")
                        .description("Target job titles, locations, remote work preferences, and target salary")
                        .storageLocation("PostgreSQL (users.preferences JSONB)")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime")
                        .lifecycleOwner("Job Matching Domain")
                        .dependencyImpact("Affects job recommendations and recruiter signals")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Profile Visibility & Privacy Settings")
                        .description("Module 15 section-level visibility, contact concealment, and recruiter signals")
                        .storageLocation("PostgreSQL (user_profile_privacies table)")
                        .classification("PERSONAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Account lifetime")
                        .lifecycleOwner("Privacy Domain")
                        .dependencyImpact("Controls visibility to external viewers")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Consent & Privacy Decisions")
                        .description("Recorded consent decisions, withdrawals, and policy audit logs")
                        .storageLocation("PostgreSQL (user_consents, user_consent_history tables)")
                        .classification("PERSONAL / LEGAL")
                        .accessibleBySelf(true)
                        .includedInExport(true)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("7 years audit retention for compliance verification")
                        .lifecycleOwner("Privacy Compliance Domain")
                        .dependencyImpact("Controls marketing and telemetry processing")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Company Memberships & Roles")
                        .description("Company affiliations, organizational roles, and permissions")
                        .storageLocation("PostgreSQL (company_members table)")
                        .classification("COMPANY_OWNED / SHARED")
                        .accessibleBySelf(true)
                        .includedInExport(false)
                        .correctionMethod("FORMAL_REQUEST")
                        .retentionRule("Retained by company as corporate personnel records")
                        .lifecycleOwner("Company Workspace Domain")
                        .dependencyImpact("Company owners must transfer ownership before account deletion")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Job Applications & Interviews")
                        .description("Applications submitted to job listings and recruitment stages")
                        .storageLocation("PostgreSQL (applications, interviews tables)")
                        .classification("SHARED / RECRUITMENT")
                        .accessibleBySelf(true)
                        .includedInExport(false)
                        .correctionMethod("NOT_APPLICABLE")
                        .retentionRule("Company hiring cycle retention (typically 1-3 years)")
                        .lifecycleOwner("Recruitment Management Domain")
                        .dependencyImpact("Interviewer notes remain confidential to hiring company")
                        .build(),
                DataInventoryDto.builder()
                        .categoryName("Authentication Credentials & Tokens")
                        .description("Bcrypt password hashes, refresh tokens, active session IDs")
                        .storageLocation("PostgreSQL (users) / Memory / Redis Token Blacklist")
                        .classification("SECURITY")
                        .accessibleBySelf(false)
                        .includedInExport(false)
                        .correctionMethod("DIRECT_EDIT")
                        .retentionRule("Immediate eviction upon session termination or password reset")
                        .lifecycleOwner("Security Domain")
                        .dependencyImpact("Strictly excluded from data exports to prevent credential leakage")
                        .build()
        );

        return DataInventoryDto.InventoryListResponse.builder()
                .categories(list)
                .totalCategories(list.size())
                .build();
    }

    // =========================================================================
    // 3. DATA ACCESS AND EXPORT
    // =========================================================================

    @Override
    @Transactional
    public DataExportRequestDto requestDataExport(Long userId) {
        User user = findUserById(userId);

        String downloadToken = UUID.randomUUID().toString().replace("-", "") + System.currentTimeMillis();
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(24);

        // Calculate size by assembling payload
        byte[] payloadBytes = generateExportBytes(user, expiresAt);

        UserDataExportRequest exportRequest = UserDataExportRequest.builder()
                .user(user)
                .status(DataExportStatus.COMPLETED)
                .exportFormat("JSON")
                .downloadToken(downloadToken)
                .fileSizeBytes((long) payloadBytes.length)
                .expiresAt(expiresAt)
                .completedAt(LocalDateTime.now())
                .build();

        UserDataExportRequest saved = dataExportRequestRepository.save(exportRequest);
        log.info("Generated personal data export for user ID: {}, size: {} bytes", userId, payloadBytes.length);

        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        userId,
                        user.getEmail(),
                        userId,
                        user.getEmail(),
                        "PERSONAL_DATA_EXPORT_REQUESTED",
                        "Generated personal data export ID " + saved.getId() + " (" + payloadBytes.length + " bytes)"
                );
            } catch (Exception ex) {
                log.warn("Failed to log export request audit: {}", ex.getMessage());
            }
        }

        return mapToExportDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DataExportRequestDto getDataExportStatus(Long userId, Long exportId) {
        findUserById(userId);
        UserDataExportRequest request = dataExportRequestRepository.findById(exportId)
                .orElseThrow(() -> new ResourceNotFoundException("UserDataExportRequest", "id", exportId));

        if (!request.getUser().getId().equals(userId)) {
            throw new BadRequestException("Unauthorized access to requested data export.");
        }
        return mapToExportDto(request);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadDataExport(Long userId, String token) {
        UserDataExportRequest request = dataExportRequestRepository.findByDownloadToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("UserDataExportRequest", "token", token));

        if (!request.getUser().getId().equals(userId)) {
            throw new BadRequestException("Unauthorized: This export belongs to another account.");
        }

        if (request.getStatus() != DataExportStatus.COMPLETED ||
                (request.getExpiresAt() != null && request.getExpiresAt().isBefore(LocalDateTime.now()))) {
            throw new BadRequestException("Data export has expired or is not available for download.");
        }

        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        userId,
                        request.getUser().getEmail(),
                        userId,
                        request.getUser().getEmail(),
                        "PERSONAL_DATA_EXPORT_DOWNLOADED",
                        "Downloaded personal data export ID " + request.getId()
                );
            } catch (Exception ex) {
                log.warn("Failed to log export download audit: {}", ex.getMessage());
            }
        }

        return generateExportBytes(request.getUser(), request.getExpiresAt());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DataExportRequestDto> getUserDataExports(Long userId) {
        findUserById(userId);
        return dataExportRequestRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::mapToExportDto)
                .collect(Collectors.toList());
    }

    private byte[] generateExportBytes(User user, LocalDateTime expiresAt) {
        Long userId = user.getId();

        // 1. Account info (sanitized, zero password/secrets)
        Map<String, Object> account = new LinkedHashMap<>();
        account.put("id", user.getId());
        account.put("firstName", user.getFirstName());
        account.put("lastName", user.getLastName());
        account.put("fullName", (user.getFirstName() + " " + user.getLastName()).trim());
        account.put("email", user.getEmail());
        account.put("role", user.getRole() != null ? user.getRole().name() : "USER");
        account.put("active", user.isActive());
        account.put("registeredAt", user.getCreatedAt());

        // 2. Personal profile
        Map<String, Object> personalProfile = new LinkedHashMap<>();
        userProfileRepository.findByUserId(userId).ifPresent(p -> {
            personalProfile.put("headline", p.getHeadline());
            personalProfile.put("aboutSummary", p.getAboutSummary());
            personalProfile.put("city", p.getCity());
            personalProfile.put("state", p.getState());
            personalProfile.put("country", p.getCountry());
            personalProfile.put("websiteUrl", p.getWebsiteUrl());
            personalProfile.put("phone", p.getPhone());
            personalProfile.put("industry", p.getIndustry());
            personalProfile.put("currentPosition", p.getCurrentPosition());
            personalProfile.put("updatedAt", p.getUpdatedAt());
        });

        // 3. Experiences
        List<Map<String, Object>> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(userId).stream()
                .map(exp -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("title", exp.getTitle());
                    map.put("companyName", exp.getCompanyName());
                    map.put("location", exp.getLocation());
                    map.put("startMonth", exp.getStartMonth());
                    map.put("startYear", exp.getStartYear());
                    map.put("endMonth", exp.getEndMonth());
                    map.put("endYear", exp.getEndYear());
                    map.put("currentlyWorking", exp.getCurrentlyWorking());
                    map.put("description", exp.getDescription());
                    return map;
                }).collect(Collectors.toList());

        // 4. Educations
        List<Map<String, Object>> educations = userEducationRepository.findByUserIdOrderByStartYearDesc(userId).stream()
                .map(edu -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("school", edu.getSchool());
                    map.put("degree", edu.getDegree());
                    map.put("fieldOfStudy", edu.getFieldOfStudy());
                    map.put("startYear", edu.getStartYear());
                    map.put("endYear", edu.getEndYear());
                    map.put("grade", edu.getGrade());
                    map.put("activities", edu.getActivities());
                    return map;
                }).collect(Collectors.toList());

        // 5. Skills
        List<Map<String, Object>> skills = userSkillRepository.findByUserIdWithSkill(userId).stream()
                .map(s -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("skillName", s.getSkill() != null ? s.getSkill().getName() : "Unknown");
                    map.put("isPrimary", s.isPrimary());
                    map.put("proficiencyLevel", s.getProficiencyLevel());
                    return map;
                }).collect(Collectors.toList());

        // 6. Projects
        List<Map<String, Object>> projects = userProjectRepository.findByUserIdOrderByIdDesc(userId).stream()
                .map(prj -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("name", prj.getName());
                    map.put("description", prj.getDescription());
                    map.put("projectUrl", prj.getProjectUrl());
                    map.put("associatedWith", prj.getAssociatedWith());
                    return map;
                }).collect(Collectors.toList());

        // 7. Certifications
        List<Map<String, Object>> certs = userCertificationRepository.findByUserIdOrderByIdDesc(userId).stream()
                .map(c -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("name", c.getName());
                    map.put("issuingOrganization", c.getIssuingOrganization());
                    map.put("issueMonth", c.getIssueMonth());
                    map.put("issueYear", c.getIssueYear());
                    map.put("expirationMonth", c.getExpirationMonth());
                    map.put("expirationYear", c.getExpirationYear());
                    map.put("credentialId", c.getCredentialId());
                    map.put("credentialUrl", c.getCredentialUrl());
                    return map;
                }).collect(Collectors.toList());

        // 8. Honors
        List<Map<String, Object>> honors = userHonorRepository.findByUserIdOrderByIdDesc(userId).stream()
                .map(h -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("title", h.getTitle());
                    map.put("issuer", h.getIssuer());
                    map.put("issueDate", h.getIssueDate());
                    map.put("description", h.getDescription());
                    return map;
                }).collect(Collectors.toList());

        // 9. Causes
        List<Map<String, Object>> causes = userCauseRepository.findByUserId(userId).stream()
                .map(c -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("causeName", c.getCauseName());
                    return map;
                }).collect(Collectors.toList());

        // 10. Documents (Metadata only, storageReference stripped)
        List<Map<String, Object>> documents = userDocumentRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(doc -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", doc.getId());
                    map.put("originalFilename", doc.getOriginalFilename());
                    map.put("category", doc.getCategory());
                    map.put("mimeType", doc.getMimeType());
                    map.put("fileSize", doc.getFileSize());
                    map.put("isPrimary", doc.getPrimary());
                    map.put("uploadedAt", doc.getCreatedAt());
                    return map;
                }).collect(Collectors.toList());

        // 11. Job Preferences
        Map<String, Object> jobPrefs = new LinkedHashMap<>();
        userJobPreferenceRepository.findByUserId(userId).ifPresent(pref -> {
            jobPrefs.put("jobCategory", pref.getJobCategory());
            jobPrefs.put("desiredJobTitles", pref.getDesiredJobTitles());
            jobPrefs.put("workModes", pref.getWorkModes());
            jobPrefs.put("preferredLocations", pref.getPreferredLocations());
            jobPrefs.put("employmentTypes", pref.getEmploymentTypes());
            jobPrefs.put("salaryMin", pref.getSalaryMin());
        });

        // 12. Privacy Settings (Module 15)
        Map<String, Object> privacy = new LinkedHashMap<>();
        userProfilePrivacyRepository.findByUserId(userId).ifPresent(p -> {
            privacy.put("visibilityMode", p.getVisibilityMode().name());
            privacy.put("showContactInfo", p.isShowContactInfo());
            privacy.put("showEmail", p.isShowEmail());
            privacy.put("showPhone", p.isShowPhone());
            privacy.put("recruiterSignal", p.isRecruiterSignal());
            privacy.put("shareUpdates", p.isShareUpdates());
        });

        // 13. Consents
        List<Map<String, Object>> consents = userConsentRepository.findByUserId(userId).stream()
                .map(c -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("consentType", c.getConsentType().name());
                    map.put("status", c.getStatus().name());
                    map.put("policyVersion", c.getPolicyVersion());
                    map.put("updatedAt", c.getUpdatedAt());
                    return map;
                }).collect(Collectors.toList());

        // Excluded categories documentation
        List<String> excludedCategories = List.of(
                "Password hashes (bcrypt) - Security protection",
                "Two-Factor Authentication Secret Keys - Security protection",
                "Active JWT and Refresh Tokens - Session integrity",
                "Internal server file storage paths - Security & filesystem protection",
                "Company-owned private candidate evaluation notes - Corporate ownership boundary",
                "Confidential feedback from other job applicants or interviewers - Third-party privacy protection"
        );

        DataExportPayload payload = DataExportPayload.builder()
                .metadata(DataExportPayload.ExportHeader.builder()
                        .platform("HirrApp Career & Talent Platform")
                        .userId(user.getId())
                        .userEmail(user.getEmail())
                        .exportedAt(LocalDateTime.now())
                        .expiresAt(expiresAt)
                        .version(APP_VERSION)
                        .build())
                .account(account)
                .personalProfile(personalProfile)
                .experiences(experiences)
                .educations(educations)
                .skills(skills)
                .projects(projects)
                .certifications(certs)
                .honorsAndAwards(honors)
                .causes(causes)
                .documents(documents)
                .jobPreferences(jobPrefs)
                .privacySettings(privacy)
                .consents(consents)
                .excludedCategories(excludedCategories)
                .build();

        try {
            ObjectMapper mapper = new ObjectMapper();
            mapper.registerModule(new JavaTimeModule());
            mapper.enable(SerializationFeature.INDENT_OUTPUT);
            return mapper.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("Failed to generate export JSON for user ID: {}", userId, e);
            throw new RuntimeException("Error assembling personal data export: " + e.getMessage());
        }
    }

    private DataExportRequestDto mapToExportDto(UserDataExportRequest r) {
        String downloadUrl = r.getStatus() == DataExportStatus.COMPLETED && r.getDownloadToken() != null
                ? "/api/profile/data-export/download?token=" + r.getDownloadToken()
                : null;

        return DataExportRequestDto.builder()
                .id(r.getId())
                .status(r.getStatus().name())
                .exportFormat(r.getExportFormat())
                .downloadUrl(downloadUrl)
                .fileSizeBytes(r.getFileSizeBytes())
                .expiresAt(r.getExpiresAt())
                .failureReason(r.getFailureReason())
                .createdAt(r.getCreatedAt())
                .completedAt(r.getCompletedAt())
                .build();
    }

    // =========================================================================
    // 4. ACCOUNT DELETION LIFECYCLE
    // =========================================================================

    @Override
    @Transactional
    public DeletionRequestDto requestAccountDeletion(Long userId, CreateDeletionRequest request) {
        User user = findUserById(userId);

        // Check if there is already a scheduled or pending request
        Optional<UserDeletionRequest> activeOpt = deletionRequestRepository
                .findFirstByUserIdAndStatusInOrderByCreatedAtDesc(userId,
                        List.of(DeletionRequestStatus.SCHEDULED, DeletionRequestStatus.BLOCKED_DEPENDENCY));

        if (activeOpt.isPresent()) {
            UserDeletionRequest existing = activeOpt.get();
            if (existing.getStatus() == DeletionRequestStatus.SCHEDULED) {
                return mapToDeletionDto(existing, false,
                        "You already have a scheduled account deletion request. Your account is scheduled to be closed on "
                                + existing.getGracePeriodEndsAt() + ".");
            }
        }

        // Re-authentication check if password is provided
        if (request.getConfirmationPassword() != null && !request.getConfirmationPassword().isBlank()) {
            if (user.getPassword() != null && !passwordEncoder.matches(request.getConfirmationPassword(), user.getPassword())) {
                throw new BadRequestException("Confirmation password does not match your current account credentials.");
            }
        }

        // Ownership Dependency Check
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(userId);
        for (CompanyMember cm : memberships) {
            if (cm.getRole() == CompanyRole.COMPANY_OWNER && cm.getStatus() == CompanyMemberStatus.ACTIVE) {
                // Check if there are other active owners for this company
                List<CompanyMember> owners = companyMemberRepository.findByCompanyIdAndRole(cm.getCompany().getId(), CompanyRole.COMPANY_OWNER);
                long activeOwners = owners.stream()
                        .filter(o -> o.getStatus() == CompanyMemberStatus.ACTIVE && !o.getUser().getId().equals(userId))
                        .count();

                if (activeOwners == 0) {
                    String blockerMsg = "Account deletion is blocked because you are the sole active Owner of company '"
                            + cm.getCompany().getName() + "'. You must transfer ownership to another team member or close the company workspace before deleting your personal account.";

                    UserDeletionRequest blockedReq = UserDeletionRequest.builder()
                            .user(user)
                            .status(DeletionRequestStatus.BLOCKED_DEPENDENCY)
                            .reason(request.getReason())
                            .blockerReason(blockerMsg)
                            .build();
                    UserDeletionRequest savedBlocked = deletionRequestRepository.save(blockedReq);
                    log.warn("Blocked deletion request for user ID: {} due to active company ownership in company ID: {}", userId, cm.getCompany().getId());
                    return mapToDeletionDto(savedBlocked, true, blockerMsg);
                }
            }
        }

        // Safe to schedule deletion with 14 days grace period
        LocalDateTime gracePeriodEndsAt = LocalDateTime.now().plusDays(14);
        UserDeletionRequest scheduled = UserDeletionRequest.builder()
                .user(user)
                .status(DeletionRequestStatus.SCHEDULED)
                .reason(request.getReason())
                .gracePeriodEndsAt(gracePeriodEndsAt)
                .confirmedAt(LocalDateTime.now())
                .build();

        UserDeletionRequest saved = deletionRequestRepository.save(scheduled);

        // Revoke active sessions
        try {
            tokenBlacklistService.clearRevocationsForUser(user.getEmail());
        } catch (Exception e) {
            log.warn("Failed to clear session tokens for user {}: {}", user.getEmail(), e.getMessage());
        }

        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        userId,
                        user.getEmail(),
                        userId,
                        user.getEmail(),
                        "ACCOUNT_DELETION_REQUESTED",
                        "Scheduled account deletion for user ID " + userId + ", grace period ends: " + gracePeriodEndsAt
                );
            } catch (Exception ex) {
                log.warn("Failed to log deletion request audit: {}", ex.getMessage());
            }
        }

        log.info("Scheduled account deletion for user ID: {}, grace period ends: {}", userId, gracePeriodEndsAt);
        return mapToDeletionDto(saved, false,
                "Your account deletion request has been scheduled. You have a 14-day grace period ending on "
                        + gracePeriodEndsAt + " to cancel this request before your personal data is permanently deleted.");
    }

    @Override
    @Transactional(readOnly = true)
    public DeletionRequestDto getDeletionStatus(Long userId) {
        findUserById(userId);
        Optional<UserDeletionRequest> latestOpt = deletionRequestRepository
                .findFirstByUserIdAndStatusInOrderByCreatedAtDesc(userId,
                        List.of(DeletionRequestStatus.SCHEDULED, DeletionRequestStatus.BLOCKED_DEPENDENCY, DeletionRequestStatus.COMPLETED));

        if (latestOpt.isEmpty()) {
            return DeletionRequestDto.builder()
                    .status("NONE")
                    .blocked(false)
                    .instructions("No active deletion request found for this account.")
                    .build();
        }

        UserDeletionRequest req = latestOpt.get();
        boolean isBlocked = req.getStatus() == DeletionRequestStatus.BLOCKED_DEPENDENCY;
        String instructions = isBlocked ? req.getBlockerReason() :
                (req.getStatus() == DeletionRequestStatus.SCHEDULED
                        ? "Account scheduled for deletion on " + req.getGracePeriodEndsAt() + ". You can cancel this request at any time prior."
                        : "Account has been processed for deletion.");

        return mapToDeletionDto(req, isBlocked, instructions);
    }

    @Override
    @Transactional
    public DeletionRequestDto cancelDeletionRequest(Long userId) {
        findUserById(userId);
        Optional<UserDeletionRequest> scheduledOpt = deletionRequestRepository
                .findFirstByUserIdAndStatusInOrderByCreatedAtDesc(userId, List.of(DeletionRequestStatus.SCHEDULED));

        if (scheduledOpt.isEmpty()) {
            throw new BadRequestException("No active scheduled account deletion request found to cancel.");
        }

        UserDeletionRequest req = scheduledOpt.get();
        req.setStatus(DeletionRequestStatus.CANCELLED);
        UserDeletionRequest saved = deletionRequestRepository.save(req);

        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        userId,
                        saved.getUser().getEmail(),
                        userId,
                        saved.getUser().getEmail(),
                        "ACCOUNT_DELETION_CANCELLED",
                        "Cancelled account deletion request ID " + saved.getId()
                );
            } catch (Exception ex) {
                log.warn("Failed to log deletion cancellation audit: {}", ex.getMessage());
            }
        }

        log.info("Cancelled account deletion request ID: {} for user ID: {}", saved.getId(), userId);
        return mapToDeletionDto(saved, false, "Account deletion request has been cancelled successfully. Your account remains active.");
    }

    @Override
    @Transactional
    public void executeAccountDeletion(Long userId, String operatorEmail) {
        User user = findUserById(userId);

        user.setDeleted(true);
        user.setActive(false);
        user.setDeletedAt(LocalDateTime.now());
        userRepository.save(user);

        // Update deletion request
        Optional<UserDeletionRequest> reqOpt = deletionRequestRepository
                .findFirstByUserIdAndStatusInOrderByCreatedAtDesc(userId, List.of(DeletionRequestStatus.SCHEDULED));
        if (reqOpt.isPresent()) {
            UserDeletionRequest req = reqOpt.get();
            req.setStatus(DeletionRequestStatus.COMPLETED);
            req.setCompletedAt(LocalDateTime.now());
            deletionRequestRepository.save(req);
        }

        // Invalidate sessions
        try {
            tokenBlacklistService.clearRevocationsForUser(user.getEmail());
        } catch (Exception e) {
            log.warn("Session revocation warning during deletion: {}", e.getMessage());
        }

        log.info("Operator {} permanently executed account deletion for user ID: {}", operatorEmail, userId);
    }

    private DeletionRequestDto mapToDeletionDto(UserDeletionRequest req, boolean isBlocked, String instructions) {
        return DeletionRequestDto.builder()
                .id(req.getId())
                .status(req.getStatus().name())
                .reason(req.getReason())
                .blockerReason(req.getBlockerReason())
                .blocked(isBlocked)
                .gracePeriodEndsAt(req.getGracePeriodEndsAt())
                .confirmedAt(req.getConfirmedAt())
                .completedAt(req.getCompletedAt())
                .createdAt(req.getCreatedAt())
                .instructions(instructions)
                .build();
    }

    // =========================================================================
    // 5. PERSONAL DATA CORRECTION
    // =========================================================================

    @Override
    @Transactional
    public CorrectionRequestDto submitCorrectionRequest(Long userId, CreateCorrectionRequest request) {
        User user = findUserById(userId);

        if (request.getFieldName() == null || request.getFieldName().isBlank()) {
            throw new BadRequestException("Target field name must be specified.");
        }
        if (request.getRequestedValue() == null || request.getRequestedValue().isBlank()) {
            throw new BadRequestException("Requested value cannot be blank.");
        }

        UserCorrectionRequest correction = UserCorrectionRequest.builder()
                .user(user)
                .fieldName(request.getFieldName().trim())
                .currentValue(request.getCurrentValue())
                .requestedValue(request.getRequestedValue().trim())
                .reason(request.getReason())
                .status(CorrectionRequestStatus.PENDING)
                .build();

        UserCorrectionRequest saved = correctionRequestRepository.save(correction);
        log.info("Created correction request ID: {} for user ID: {}, field: {}", saved.getId(), userId, saved.getFieldName());

        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        userId,
                        user.getEmail(),
                        userId,
                        user.getEmail(),
                        "DATA_CORRECTION_REQUESTED",
                        "Submitted correction request for field '" + saved.getFieldName() + "'"
                );
            } catch (Exception ex) {
                log.warn("Failed to log correction request audit: {}", ex.getMessage());
            }
        }

        return mapToCorrectionDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorrectionRequestDto> getUserCorrectionRequests(Long userId) {
        findUserById(userId);
        return correctionRequestRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::mapToCorrectionDto)
                .collect(Collectors.toList());
    }

    private CorrectionRequestDto mapToCorrectionDto(UserCorrectionRequest c) {
        return CorrectionRequestDto.builder()
                .id(c.getId())
                .fieldName(c.getFieldName())
                .currentValue(c.getCurrentValue())
                .requestedValue(c.getRequestedValue())
                .reason(c.getReason())
                .status(c.getStatus().name())
                .reviewNotes(c.getReviewNotes())
                .createdAt(c.getCreatedAt())
                .reviewedAt(c.getReviewedAt())
                .build();
    }

    // =========================================================================
    // 6. UNIFIED PRIVACY REQUESTS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<PrivacyRequestSummaryDto> getAllPrivacyRequests(Long userId) {
        findUserById(userId);
        List<PrivacyRequestSummaryDto> summaries = new ArrayList<>();

        // 1. Data Exports
        dataExportRequestRepository.findByUserIdOrderByCreatedAtDesc(userId).forEach(e -> {
            summaries.add(PrivacyRequestSummaryDto.builder()
                    .requestType("DATA_EXPORT")
                    .requestId(e.getId())
                    .status(e.getStatus().name())
                    .summary("Personal Data Export (" + e.getExportFormat() + ")")
                    .details(e.getStatus() == DataExportStatus.COMPLETED ? "Completed - " + e.getFileSizeBytes() + " bytes" : e.getFailureReason())
                    .createdAt(e.getCreatedAt())
                    .completedAt(e.getCompletedAt())
                    .build());
        });

        // 2. Account Deletions
        deletionRequestRepository.findByUserIdOrderByCreatedAtDesc(userId).forEach(d -> {
            summaries.add(PrivacyRequestSummaryDto.builder()
                    .requestType("ACCOUNT_DELETION")
                    .requestId(d.getId())
                    .status(d.getStatus().name())
                    .summary("Account & Personal Data Deletion Request")
                    .details(d.getBlockerReason() != null ? d.getBlockerReason() : d.getReason())
                    .createdAt(d.getCreatedAt())
                    .completedAt(d.getCompletedAt())
                    .build());
        });

        // 3. Correction Requests
        correctionRequestRepository.findByUserIdOrderByCreatedAtDesc(userId).forEach(c -> {
            summaries.add(PrivacyRequestSummaryDto.builder()
                    .requestType("DATA_CORRECTION")
                    .requestId(c.getId())
                    .status(c.getStatus().name())
                    .summary("Correction: " + c.getFieldName())
                    .details("Requested: " + c.getRequestedValue())
                    .createdAt(c.getCreatedAt())
                    .completedAt(c.getReviewedAt())
                    .build());
        });

        // Sort descending by creation date
        summaries.sort((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
        return summaries;
    }

    // =========================================================================
    // 7. RETENTION CLEANUP
    // =========================================================================

    @Override
    @Transactional
    public int cleanupExpiredExports() {
        LocalDateTime now = LocalDateTime.now();
        List<UserDataExportRequest> expired = dataExportRequestRepository
                .findByStatusAndExpiresAtBefore(DataExportStatus.COMPLETED, now);

        for (UserDataExportRequest req : expired) {
            req.setStatus(DataExportStatus.EXPIRED);
            req.setDownloadToken(null);
            dataExportRequestRepository.save(req);
        }
        if (!expired.isEmpty()) {
            log.info("Expired {} old personal data exports.", expired.size());
        }
        return expired.size();
    }

    @Override
    @Transactional
    public int processEligibleDeletions() {
        LocalDateTime now = LocalDateTime.now();
        List<UserDeletionRequest> eligible = deletionRequestRepository
                .findByStatusAndGracePeriodEndsAtBefore(DeletionRequestStatus.SCHEDULED, now);

        int count = 0;
        for (UserDeletionRequest req : eligible) {
            try {
                executeAccountDeletion(req.getUser().getId(), "SYSTEM_RETENTION_SCHEDULER");
                count++;
            } catch (Exception e) {
                log.error("Failed to execute scheduled account deletion for user ID {}: {}", req.getUser().getId(), e.getMessage());
            }
        }
        if (count > 0) {
            log.info("Processed {} scheduled account deletions whose grace period expired.", count);
        }
        return count;
    }

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }
}

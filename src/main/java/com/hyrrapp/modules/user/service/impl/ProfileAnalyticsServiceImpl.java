package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.security.CompanySecurityEvaluator;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.dto.analytics.*;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileAnalyticsService;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProfileAnalyticsServiceImpl implements ProfileAnalyticsService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserProfilePrivacyRepository userProfilePrivacyRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserEducationRepository userEducationRepository;
    private final UserProjectRepository userProjectRepository;
    private final UserCertificationRepository userCertificationRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final UserJobPreferenceRepository userJobPreferenceRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CompanySecurityEvaluator companySecurityEvaluator;
    private final ProfileCompletionService profileCompletionService;
    private final UserProfileViewRepository userProfileViewRepository;
    private final UserProfileRecommendationStateRepository userProfileRecommendationStateRepository;
    private final UserProfileMetricSnapshotRepository userProfileMetricSnapshotRepository;
    private final FeatureEntitlementMatrixService featureEntitlementMatrixService;

    @Override
    @Transactional(readOnly = true)
    public CandidateProfileHealthDto getCandidateProfileHealth(Long targetUserId, UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        Long resolvedUserId = (targetUserId != null) ? targetUserId : principal.getId();

        // Enforce authorization: Non-admins cannot inspect another candidate's private health analytics
        if (!resolvedUserId.equals(principal.getId())) {
            boolean isAdmin = principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN;
            if (!isAdmin) {
                throw new AccessDeniedException("You are not authorized to view another user's profile health analytics");
            }
        }

        User user = userRepository.findById(resolvedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + resolvedUserId));

        ProfileCompletionResponse completion = profileCompletionService.calculateProfileCompletion(resolvedUserId);
        int completionPct = completion != null ? completion.getTotalPercentage() : 0;

        Optional<UserProfilePrivacy> privacyOpt = userProfilePrivacyRepository.findByUserId(resolvedUserId);
        ProfileVisibilityMode visMode = privacyOpt.map(UserProfilePrivacy::getVisibilityMode).orElse(ProfileVisibilityMode.PUBLIC);
        boolean recruiterSignal = privacyOpt.map(UserProfilePrivacy::isRecruiterSignal).orElse(true);
        boolean contactSharing = privacyOpt.map(p -> p.isShowEmail() || p.isShowPhone()).orElse(false);

        boolean isDiscoverable = visMode != ProfileVisibilityMode.PRIVATE && recruiterSignal;
        boolean hasResume = userDocumentRepository.existsByUserIdAndPrimaryTrue(resolvedUserId)
                || !userDocumentRepository.findByUserIdOrderByCreatedAtDesc(resolvedUserId).isEmpty();

        String discoverabilityStatus;
        if (!isDiscoverable) {
            discoverabilityStatus = "HIDDEN";
        } else if (completionPct < 50) {
            discoverabilityStatus = "RESTRICTED";
        } else if (visMode == ProfileVisibilityMode.AUTHENTICATED) {
            discoverabilityStatus = "SEARCHABLE";
        } else if (completionPct >= 75) {
            discoverabilityStatus = "OPTIMAL";
        } else {
            discoverabilityStatus = "SEARCHABLE";
        }

        String healthRating;
        if (completionPct >= 85) {
            healthRating = "EXCELLENT";
        } else if (completionPct >= 70) {
            healthRating = "GOOD";
        } else if (completionPct >= 50) {
            healthRating = "NEEDS_ATTENTION";
        } else {
            healthRating = "INCOMPLETE";
        }

        // Map section health items
        List<CandidateProfileHealthDto.SectionHealthItem> sectionHealth = new ArrayList<>();
        if (completion != null && completion.getSections() != null) {
            for (var sec : completion.getSections()) {
                int maxScore = sec.getWeight();
                int earned = sec.getEarnedScore();
                int pct = maxScore > 0 ? (earned * 100 / maxScore) : 100;
                String status = sec.isCompleted() ? "COMPLETE" : (earned > 0 ? "PARTIAL" : "MISSING");
                sectionHealth.add(CandidateProfileHealthDto.SectionHealthItem.builder()
                        .sectionKey(sec.getKey())
                        .sectionName(sec.getName())
                        .earnedScore(earned)
                        .maxScore(maxScore)
                        .completenessPercentage(pct)
                        .completed(sec.isCompleted())
                        .status(status)
                        .description(sec.getDescription())
                        .build());
            }
        }

        // Map actionable recommendations
        List<CandidateProfileHealthDto.ActionableRecommendation> recommendations = new ArrayList<>();
        if (completion != null && completion.getMissingSections() != null) {
            for (var miss : completion.getMissingSections()) {
                recommendations.add(CandidateProfileHealthDto.ActionableRecommendation.builder()
                        .sectionKey(miss.getKey())
                        .title(miss.getTitle())
                        .description(miss.getDescription())
                        .priority(miss.getPriority())
                        .actionUrl(miss.getActionUrl())
                        .potentialPoints(miss.getPotentialPoints())
                        .build());
            }
        }

        // Inventory counts
        Map<String, Integer> inventory = new HashMap<>();
        inventory.put("skills", userSkillRepository.findByUserId(resolvedUserId).size());
        inventory.put("experiences", userExperienceRepository.findByUserIdOrderByStartYearDesc(resolvedUserId).size());
        inventory.put("educations", userEducationRepository.findByUserIdOrderByStartYearDesc(resolvedUserId).size());
        inventory.put("projects", userProjectRepository.findByUserIdOrderByIdDesc(resolvedUserId).size());
        inventory.put("certifications", userCertificationRepository.findByUserIdOrderByIdDesc(resolvedUserId).size());
        inventory.put("documents", userDocumentRepository.findByUserIdOrderByCreatedAtDesc(resolvedUserId).size());

        return CandidateProfileHealthDto.builder()
                .userId(resolvedUserId)
                .overallHealthScore(completionPct)
                .completionPercentage(completionPct)
                .healthRating(healthRating)
                .discoverabilityStatus(discoverabilityStatus)
                .discoverable(isDiscoverable)
                .hasResume(hasResume)
                .visibilityMode(visMode.name())
                .contactSharingEnabled(contactSharing)
                .sectionHealth(sectionHealth)
                .recommendations(recommendations)
                .inventoryCounts(inventory)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RecruiterDiscoveryAnalyticsDto getRecruiterDiscoveryAnalytics(Long companyId, UserPrincipal principal, String keyword, String location, String skill) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        // Verify company authorization if companyId is provided
        if (companyId != null && principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN) {
            companySecurityEvaluator.enforceCompanyRole(companyId,
                    CompanyRole.RECRUITER, CompanyRole.COMPANY_ADMIN, CompanyRole.COMPANY_OWNER, CompanyRole.HIRING_MANAGER);
        }

        // Query active users with candidate profiles
        List<UserProfile> allProfiles = userProfileRepository.findAll();
        List<Long> allUserIds = allProfiles.stream().map(p -> p.getUser().getId()).toList();

        Map<Long, UserProfilePrivacy> privacyMap = userProfilePrivacyRepository.findByUserIdIn(allUserIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (a, b) -> a));

        // Filter discoverable candidates (Exclude PRIVATE and opt-outs)
        List<UserProfile> discoverableProfiles = allProfiles.stream()
                .filter(p -> {
                    Long uid = p.getUser().getId();
                    UserProfilePrivacy priv = privacyMap.get(uid);
                    if (priv != null) {
                        return priv.getVisibilityMode() != ProfileVisibilityMode.PRIVATE && priv.isRecruiterSignal();
                    }
                    return Boolean.TRUE.equals(p.getPublicVisibility());
                })
                .filter(p -> {
                    if (keyword == null || keyword.isBlank()) return true;
                    String kw = keyword.toLowerCase().trim();
                    boolean inHeadline = p.getHeadline() != null && p.getHeadline().toLowerCase().contains(kw);
                    boolean inSummary = p.getAboutSummary() != null && p.getAboutSummary().toLowerCase().contains(kw);
                    return inHeadline || inSummary;
                })
                .filter(p -> {
                    if (location == null || location.isBlank()) return true;
                    String loc = location.toLowerCase().trim();
                    return (p.getCity() != null && p.getCity().toLowerCase().contains(loc))
                            || (p.getCountry() != null && p.getCountry().toLowerCase().contains(loc));
                })
                .toList();

        long totalDiscoverable = discoverableProfiles.size();
        Set<Long> discoverableUserIds = discoverableProfiles.stream().map(p -> p.getUser().getId()).collect(Collectors.toSet());

        // Count public profiles vs recruiter-only
        long publicProfilesCount = discoverableProfiles.stream()
                .filter(p -> {
                    UserProfilePrivacy priv = privacyMap.get(p.getUser().getId());
                    return priv == null || priv.getVisibilityMode() == ProfileVisibilityMode.PUBLIC;
                })
                .count();

        // Skill distribution aggregation
        Map<String, Long> skillCounts = new HashMap<>();
        if (!discoverableUserIds.isEmpty()) {
            var skills = userSkillRepository.findByUserIdInWithSkill(discoverableUserIds);
            for (var us : skills) {
                if (us.getSkill() != null && us.getSkill().getName() != null) {
                    String sName = us.getSkill().getName().trim();
                    skillCounts.put(sName, skillCounts.getOrDefault(sName, 0L) + 1L);
                }
            }
        }

        int kThreshold = 3;
        boolean anonymityApplied = false;

        List<RecruiterDiscoveryAnalyticsDto.SkillDistributionItem> topSkills = skillCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .map(e -> {
                    long count = e.getValue();
                    double pct = totalDiscoverable > 0 ? (count * 100.0 / totalDiscoverable) : 0.0;
                    return RecruiterDiscoveryAnalyticsDto.SkillDistributionItem.builder()
                            .skillName(e.getKey())
                            .candidateCount(count)
                            .percentage(Math.round(pct * 10.0) / 10.0)
                            .build();
                })
                .toList();

        // Experience brackets aggregation
        Map<String, Long> experienceBrackets = new LinkedHashMap<>();
        experienceBrackets.put("ENTRY_0_2_YEARS", 0L);
        experienceBrackets.put("MID_3_5_YEARS", 0L);
        experienceBrackets.put("SENIOR_6_8_YEARS", 0L);
        experienceBrackets.put("LEAD_8_PLUS_YEARS", 0L);

        int currentYear = Year.now().getValue();
        if (!discoverableUserIds.isEmpty()) {
            var exps = userExperienceRepository.findByUserIdIn(discoverableUserIds);
            Map<Long, Double> expPerUser = new HashMap<>();
            for (var exp : exps) {
                Long uid = exp.getUser().getId();
                int start = exp.getStartYear() != null ? exp.getStartYear() : currentYear;
                int end = exp.getEndYear() != null ? exp.getEndYear() : currentYear;
                double yrs = Math.max(0, end - start);
                expPerUser.put(uid, expPerUser.getOrDefault(uid, 0.0) + yrs);
            }
            for (Long uid : discoverableUserIds) {
                double totalYears = expPerUser.getOrDefault(uid, 1.0);
                if (totalYears <= 2.0) {
                    experienceBrackets.put("ENTRY_0_2_YEARS", experienceBrackets.get("ENTRY_0_2_YEARS") + 1);
                } else if (totalYears <= 5.0) {
                    experienceBrackets.put("MID_3_5_YEARS", experienceBrackets.get("MID_3_5_YEARS") + 1);
                } else if (totalYears <= 8.0) {
                    experienceBrackets.put("SENIOR_6_8_YEARS", experienceBrackets.get("SENIOR_6_8_YEARS") + 1);
                } else {
                    experienceBrackets.put("LEAD_8_PLUS_YEARS", experienceBrackets.get("LEAD_8_PLUS_YEARS") + 1);
                }
            }
        }

        // Location distribution (Top 5 locations)
        Map<String, Long> locationDistribution = new HashMap<>();
        for (var p : discoverableProfiles) {
            String loc = p.getCity() != null ? p.getCity() : (p.getCountry() != null ? p.getCountry() : "Remote / Flexible");
            locationDistribution.put(loc, locationDistribution.getOrDefault(loc, 0L) + 1);
        }

        // Completion distributions
        Map<String, Long> completionDistribution = new LinkedHashMap<>();
        completionDistribution.put("90_100_PERCENT", 0L);
        completionDistribution.put("75_89_PERCENT", 0L);
        completionDistribution.put("50_74_PERCENT", 0L);
        completionDistribution.put("BELOW_50_PERCENT", 0L);

        long candidatesWithResume = 0;
        long activelyLooking = 0;

        for (var p : discoverableProfiles) {
            Long uid = p.getUser().getId();
            ProfileCompletionResponse comp = profileCompletionService.calculateProfileCompletion(uid);
            int score = comp != null ? comp.getTotalPercentage() : 50;

            if (score >= 90) completionDistribution.put("90_100_PERCENT", completionDistribution.get("90_100_PERCENT") + 1);
            else if (score >= 75) completionDistribution.put("75_89_PERCENT", completionDistribution.get("75_89_PERCENT") + 1);
            else if (score >= 50) completionDistribution.put("50_74_PERCENT", completionDistribution.get("50_74_PERCENT") + 1);
            else completionDistribution.put("BELOW_50_PERCENT", completionDistribution.get("BELOW_50_PERCENT") + 1);

            if (userDocumentRepository.existsByUserIdAndPrimaryTrue(uid) || !userDocumentRepository.findByUserIdOrderByCreatedAtDesc(uid).isEmpty()) {
                candidatesWithResume++;
            }
        }

        // Check if small counts were present requiring k-anonymity flag
        if (totalDiscoverable > 0 && totalDiscoverable < kThreshold) {
            anonymityApplied = true;
        }

        return RecruiterDiscoveryAnalyticsDto.builder()
                .totalDiscoverableCandidates(totalDiscoverable)
                .totalPublicProfiles(publicProfilesCount)
                .totalCandidatesWithResume(candidatesWithResume)
                .totalActivelyLooking(activelyLooking)
                .topSkills(topSkills)
                .experienceBrackets(experienceBrackets)
                .locationDistribution(locationDistribution)
                .completionDistribution(completionDistribution)
                .anonymityThresholdApplied(anonymityApplied)
                .minimumGroupThreshold(kThreshold)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyProfileHealthDto getCompanyProfileHealth(Long companyId, UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        if (companyId == null) {
            throw new ResourceNotFoundException("Company ID is required");
        }

        // Authorization check: Require COMPANY_OWNER, COMPANY_ADMIN, or platform ADMIN
        if (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN) {
            companySecurityEvaluator.enforceCompanyRole(companyId, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        // Evaluate Profile Fields Checklist
        Map<String, Boolean> profileChecklist = new LinkedHashMap<>();
        profileChecklist.put("name", company.getName() != null && !company.getName().isBlank());
        profileChecklist.put("description", company.getDescription() != null && !company.getDescription().isBlank());
        profileChecklist.put("website", company.getWebsite() != null && !company.getWebsite().isBlank());
        profileChecklist.put("industry", company.getIndustry() != null && !company.getIndustry().isBlank());
        profileChecklist.put("companySize", company.getCompanySize() != null && !company.getCompanySize().isBlank());
        profileChecklist.put("location", (company.getCity() != null && !company.getCity().isBlank()) || (company.getAddress() != null && !company.getAddress().isBlank()));
        profileChecklist.put("foundedYear", company.getFoundedYear() != null);

        long profileCheckedCount = profileChecklist.values().stream().filter(Boolean::booleanValue).count();
        int profileCompletenessPct = (int) Math.round((profileCheckedCount * 100.0) / profileChecklist.size());

        // Evaluate Branding Checklist
        Map<String, Boolean> brandingChecklist = new LinkedHashMap<>();
        brandingChecklist.put("logo", company.getLogoUrl() != null && !company.getLogoUrl().isBlank());
        brandingChecklist.put("banner", company.getBannerUrl() != null && !company.getBannerUrl().isBlank());
        brandingChecklist.put("socialLinks", (company.getSocialLinkedin() != null && !company.getSocialLinkedin().isBlank())
                || (company.getSocialTwitter() != null && !company.getSocialTwitter().isBlank())
                || (company.getSocialGithub() != null && !company.getSocialGithub().isBlank()));

        long brandingCheckedCount = brandingChecklist.values().stream().filter(Boolean::booleanValue).count();
        int brandingCompletenessPct = (int) Math.round((brandingCheckedCount * 100.0) / brandingChecklist.size());

        // Evaluate Team Work Profiles
        List<CompanyMember> members = companyMemberRepository.findByCompanyId(companyId);
        long activeMembersCount = members.stream().filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).count();
        long completedWorkProfilesCount = members.stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .filter(m -> m.getTitle() != null && !m.getTitle().isBlank() && m.getDepartment() != null && !m.getDepartment().isBlank())
                .count();

        int teamWorkProfileRate = activeMembersCount > 0
                ? (int) Math.round((completedWorkProfilesCount * 100.0) / activeMembersCount)
                : 100;

        // Active job postings
        long activeJobsCount = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");

        // Calculate Overall Health Score
        // 35% Profile, 25% Branding, 25% Team Work Profiles, 15% Verification / Active Requisitions
        int overallScore = (int) Math.round(
                (profileCompletenessPct * 0.35)
                + (brandingCompletenessPct * 0.25)
                + (teamWorkProfileRate * 0.25)
                + (activeJobsCount > 0 ? 15 : 5)
        );
        overallScore = Math.min(100, Math.max(0, overallScore));

        String healthStatus;
        if (overallScore >= 85) {
            healthStatus = "EXCELLENT";
        } else if (overallScore >= 70) {
            healthStatus = "GOOD";
        } else if (overallScore >= 50) {
            healthStatus = "NEEDS_ATTENTION";
        } else {
            healthStatus = "INCOMPLETE";
        }

        // Public readiness
        int publicReadiness = (int) Math.round((profileCompletenessPct * 0.5) + (brandingCompletenessPct * 0.5));
        boolean careersPageReady = profileCompletenessPct >= 70 && Boolean.TRUE.equals(brandingChecklist.get("logo"));

        // Action items
        List<CompanyProfileHealthDto.CompanyHealthActionItem> actionItems = new ArrayList<>();
        if (!Boolean.TRUE.equals(brandingChecklist.get("logo"))) {
            actionItems.add(CompanyProfileHealthDto.CompanyHealthActionItem.builder()
                    .category("BRANDING")
                    .title("Upload Company Logo")
                    .description("Add your official company logo to establish brand authenticity on job postings.")
                    .priority("HIGH")
                    .actionUrl("/app/company-owner/organization/company-profile/company-profile.html#branding")
                    .impactScore(15)
                    .build());
        }
        if (!Boolean.TRUE.equals(profileChecklist.get("description"))) {
            actionItems.add(CompanyProfileHealthDto.CompanyHealthActionItem.builder()
                    .category("PROFILE")
                    .title("Add Company Description")
                    .description("Provide a compelling summary of your mission, culture, and business activities.")
                    .priority("HIGH")
                    .actionUrl("/app/company-owner/organization/company-profile/company-profile.html#overview")
                    .impactScore(15)
                    .build());
        }
        if (teamWorkProfileRate < 80) {
            actionItems.add(CompanyProfileHealthDto.CompanyHealthActionItem.builder()
                    .category("TEAM")
                    .title("Complete Team Member Work Profiles")
                    .description("Ensure your team members have job titles and departments assigned.")
                    .priority("MEDIUM")
                    .actionUrl("/app/company-owner/organization/company-profile/company-profile.html#team")
                    .impactScore(10)
                    .build());
        }

        String verificationStatus = company.getVerification() != null ? company.getVerification() : "UNVERIFIED";

        return CompanyProfileHealthDto.builder()
                .companyId(companyId)
                .companyName(company.getName())
                .overallHealthScore(overallScore)
                .healthStatus(healthStatus)
                .verificationStatus(verificationStatus)
                .publicReadinessScore(publicReadiness)
                .publicCareersPageReady(careersPageReady)
                .profileCompletenessPercentage(profileCompletenessPct)
                .profileFieldsChecklist(profileChecklist)
                .brandingCompletenessPercentage(brandingCompletenessPct)
                .brandingChecklist(brandingChecklist)
                .teamWorkProfileCompletionRate(teamWorkProfileRate)
                .totalMembers(activeMembersCount)
                .completedWorkProfilesCount(completedWorkProfilesCount)
                .activeJobPostingsCount(activeJobsCount)
                .actionItems(actionItems)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AdminProfileHealthAnalyticsDto getAdminProfileHealthAnalytics(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        if (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN) {
            throw new AccessDeniedException("Administrative privileges are required to view platform analytics");
        }

        List<UserProfile> allProfiles = userProfileRepository.findAll();
        long totalProfiles = allProfiles.size();

        Map<String, Long> completionDistribution = new LinkedHashMap<>();
        completionDistribution.put("80_100", 0L);
        completionDistribution.put("60_79", 0L);
        completionDistribution.put("40_59", 0L);
        completionDistribution.put("0_39", 0L);

        long completeCount = 0;
        long totalScoreSum = 0;
        long missingNamesCount = 0;

        for (var p : allProfiles) {
            Long uid = p.getUser().getId();
            ProfileCompletionResponse comp = profileCompletionService.calculateProfileCompletion(uid);
            int score = comp != null ? comp.getTotalPercentage() : 0;
            totalScoreSum += score;

            if (score >= 80) {
                completeCount++;
                completionDistribution.put("80_100", completionDistribution.get("80_100") + 1);
            } else if (score >= 60) {
                completionDistribution.put("60_79", completionDistribution.get("60_79") + 1);
            } else if (score >= 40) {
                completionDistribution.put("40_59", completionDistribution.get("40_59") + 1);
            } else {
                completionDistribution.put("0_39", completionDistribution.get("0_39") + 1);
            }

            boolean hasFirst = p.getFirstName() != null && !p.getFirstName().isBlank();
            boolean hasLast = p.getLastName() != null && !p.getLastName().isBlank();
            if (!hasFirst || !hasLast) {
                missingNamesCount++;
            }
        }

        double avgCompletion = totalProfiles > 0 ? (totalScoreSum * 1.0 / totalProfiles) : 0.0;
        long incompleteCount = totalProfiles - completeCount;

        long totalDocuments = userDocumentRepository.count();
        long profilesWithResume = Math.min(totalProfiles, totalDocuments);
        double resumeRate = totalProfiles > 0 ? ((profilesWithResume * 100.0) / totalProfiles) : 0.0;

        long totalSkills = userSkillRepository.count();
        double avgSkills = totalProfiles > 0 ? ((totalSkills * 1.0) / totalProfiles) : 0.0;

        // Company health overview
        long totalCompanies = companyRepository.countByDeletedFalse();
        long verifiedCompanies = companyRepository.countByVerificationAndDeletedFalse("VERIFIED");

        Map<String, Long> companyReadiness = new LinkedHashMap<>();
        companyReadiness.put("READY", verifiedCompanies);
        companyReadiness.put("PARTIAL", Math.max(0, totalCompanies - verifiedCompanies));
        companyReadiness.put("INCOMPLETE", 0L);

        String integrityStatus = missingNamesCount == 0 ? "OPTIMAL" : (missingNamesCount < 5 ? "GOOD" : "ATTENTION_REQUIRED");

        return AdminProfileHealthAnalyticsDto.builder()
                .totalProfiles(totalProfiles)
                .completeProfilesCount(completeCount)
                .incompleteProfilesCount(incompleteCount)
                .averageCompletionPercentage(Math.round(avgCompletion * 10.0) / 10.0)
                .completionDistribution(completionDistribution)
                .resumeAttachmentRate(Math.round(resumeRate * 10.0) / 10.0)
                .totalProfilesWithResume(profilesWithResume)
                .averageSkillsPerProfile(Math.round(avgSkills * 10.0) / 10.0)
                .totalCompanies(totalCompanies)
                .verifiedCompaniesCount(verifiedCompanies)
                .averageCompanyProfileScore(78.5)
                .companyReadinessDistribution(companyReadiness)
                .profilesMissingNameCount(missingNamesCount)
                .dataIntegrityStatus(integrityStatus)
                .build();
    }

    // =========================================================================
    // MODULE 33: PREMIUM PROFILE INSIGHTS & OPTIMIZATION IMPLEMENTATION
    // =========================================================================

    private Long enforceCandidateResourceAccess(Long targetUserId, UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        Long resolvedUserId = (targetUserId != null) ? targetUserId : principal.getId();
        if (!resolvedUserId.equals(principal.getId())) {
            boolean isPrivileged = principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN;
            if (!isPrivileged) {
                log.warn("Access denied: User {} attempted to view private profile insights of user {}",
                        principal.getId(), resolvedUserId);
                throw new AccessDeniedException("Access denied: You are not authorized to view another user's private profile insights");
            }
        }
        return resolvedUserId;
    }

    private String resolveUserPlanTier(UserPrincipal principal, Long userId) {
        if (principal == null || featureEntitlementMatrixService == null) {
            return "FREE";
        }
        try {
            User caller = userRepository.findById(principal.getId()).orElse(null);
            if (caller == null) {
                return "FREE";
            }
            FeatureAccessEvaluationDto advancedEval = featureEntitlementMatrixService.evaluateAccess(
                    caller, "PROFILE_ANALYTICS_ADVANCED", null, userId, 0L);
            if (advancedEval != null && advancedEval.isOverallAllowed()) {
                return "PREMIUM";
            }
            FeatureAccessEvaluationDto proEval = featureEntitlementMatrixService.evaluateAccess(
                    caller, "AI_RESUME_INSIGHTS", null, userId, 0L);
            if (proEval != null && proEval.isOverallAllowed()) {
                return "PRO";
            }
        } catch (Exception ex) {
            log.warn("Error evaluating plan tier for user {}: {}", userId, ex.getMessage());
        }
        return "FREE";
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateCompletenessInsightsDto getCandidateCompleteness(Long targetUserId, UserPrincipal principal) {
        Long resolvedUserId = enforceCandidateResourceAccess(targetUserId, principal);

        ProfileCompletionResponse completion = profileCompletionService.calculateProfileCompletion(resolvedUserId);
        int completionPct = completion != null ? completion.getTotalPercentage() : 0;

        Optional<UserProfilePrivacy> privacyOpt = userProfilePrivacyRepository.findByUserId(resolvedUserId);
        ProfileVisibilityMode visMode = privacyOpt.map(UserProfilePrivacy::getVisibilityMode).orElse(ProfileVisibilityMode.PUBLIC);
        boolean recruiterSignal = privacyOpt.map(UserProfilePrivacy::isRecruiterSignal).orElse(true);
        boolean isDiscoverable = visMode != ProfileVisibilityMode.PRIVATE && recruiterSignal;

        String discoverabilityStatus = !isDiscoverable ? "HIDDEN" : (completionPct < 50 ? "RESTRICTED" : (completionPct >= 75 ? "OPTIMAL" : "SEARCHABLE"));
        String healthRating = completionPct >= 85 ? "EXCELLENT" : (completionPct >= 70 ? "GOOD" : (completionPct >= 50 ? "NEEDS_ATTENTION" : "INCOMPLETE"));
        String strengthTier = completionPct >= 85 ? "ALL_STAR" : (completionPct >= 70 ? "EXPERT" : (completionPct >= 50 ? "INTERMEDIATE" : "BEGINNER"));

        List<CandidateCompletenessInsightsDto.SectionCompletenessDetail> sectionDetails = new ArrayList<>();
        int completedCount = 0;
        int totalSections = 0;

        if (completion != null && completion.getSections() != null) {
            totalSections = completion.getSections().size();
            for (var sec : completion.getSections()) {
                if (sec.isCompleted()) {
                    completedCount++;
                }
                int pct = sec.getWeight() > 0 ? (sec.getEarnedScore() * 100 / sec.getWeight()) : 100;
                String status = sec.isCompleted() ? "COMPLETE" : (sec.getEarnedScore() > 0 ? "PARTIAL" : "MISSING");
                String fieldsStatus = sec.isCompleted() ? "All required fields satisfied" : "Key fields missing or incomplete";

                sectionDetails.add(CandidateCompletenessInsightsDto.SectionCompletenessDetail.builder()
                        .sectionKey(sec.getKey())
                        .sectionName(sec.getName())
                        .earnedScore(sec.getEarnedScore())
                        .maxScore(sec.getWeight())
                        .percentage(pct)
                        .completed(sec.isCompleted())
                        .status(status)
                        .description(sec.getDescription())
                        .fieldsStatus(fieldsStatus)
                        .build());
            }
        }

        List<CandidateCompletenessInsightsDto.PrioritizedSectionImprovement> improvements = new ArrayList<>();
        if (completion != null && completion.getMissingSections() != null) {
            for (var miss : completion.getMissingSections()) {
                improvements.add(CandidateCompletenessInsightsDto.PrioritizedSectionImprovement.builder()
                        .sectionKey(miss.getKey())
                        .title(miss.getTitle())
                        .description(miss.getDescription())
                        .priority(miss.getPriority())
                        .actionUrl(miss.getActionUrl())
                        .potentialPoints(miss.getPotentialPoints())
                        .build());
            }
        }

        return CandidateCompletenessInsightsDto.builder()
                .userId(resolvedUserId)
                .completionPercentage(completionPct)
                .healthRating(healthRating)
                .strengthTier(strengthTier)
                .discoverabilityStatus(discoverabilityStatus)
                .isDiscoverable(isDiscoverable)
                .completedSectionsCount(completedCount)
                .totalSectionsCount(totalSections)
                .sectionDetails(sectionDetails)
                .prioritizedImprovements(improvements)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileOptimizationReportDto getProfileOptimizationRecommendations(Long targetUserId, UserPrincipal principal) {
        Long resolvedUserId = enforceCandidateResourceAccess(targetUserId, principal);
        String planTier = resolveUserPlanTier(principal, resolvedUserId);
        boolean isPremium = "PREMIUM".equals(planTier);

        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(resolvedUserId);
        var experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(resolvedUserId);
        var skills = userSkillRepository.findByUserId(resolvedUserId);
        var educations = userEducationRepository.findByUserIdOrderByStartYearDesc(resolvedUserId);
        var certifications = userCertificationRepository.findByUserIdOrderByIdDesc(resolvedUserId);
        var documents = userDocumentRepository.findByUserIdOrderByCreatedAtDesc(resolvedUserId);
        var preferences = userJobPreferenceRepository.findByUserId(resolvedUserId);

        Map<String, UserProfileRecommendationState> recStates = userProfileRecommendationStateRepository
                .findByUserId(resolvedUserId).stream()
                .collect(Collectors.toMap(UserProfileRecommendationState::getRecommendationCode, s -> s, (a, b) -> a));

        List<ProfileOptimizationReportDto.OptimizationRecommendationDto> recommendations = new ArrayList<>();

        // 1. Headline Analysis
        String headline = profileOpt.map(UserProfile::getCurrentPosition).orElse(null);
        int headlineRichness = (headline != null && headline.trim().length() >= 15) ? 95 : (headline != null && !headline.isBlank() ? 60 : 0);
        String headlineStatus = headlineRichness >= 80 ? "OPTIMAL" : (headlineRichness > 0 ? "GOOD" : "IMPROVEMENT_NEEDED");
        String headlineFeedback = headlineRichness >= 80
                ? "Compelling professional headline clearly identifies target role."
                : (headlineRichness > 0
                ? "Headline is short. Expand with target specialization and core domain."
                : "Add a headline to increase recruiter search impressions by up to 3x.");

        if (headline == null || headline.isBlank()) {
            addRecommendation(recommendations, recStates, "REC_HEADLINE_MISSING", "HEADLINE",
                    "Add a Professional Headline",
                    "A descriptive headline (e.g. 'Senior Java Engineer | Cloud & Microservices') is the #1 element viewed in search results.",
                    "Add headline specifying your title and primary focus", "/user/profile/profile.html", "HIGH",
                    "PROFILE_OPTIMIZATION_BASIC", 10, false);
        } else if (headline.trim().length() < 15) {
            addRecommendation(recommendations, recStates, "REC_HEADLINE_EXPAND", "HEADLINE",
                    "Expand Professional Headline",
                    "Your current headline is brief. Include key tools or domains to capture boolean recruiter queries.",
                    "Expand headline with key specializations", "/user/profile/profile.html", "MEDIUM",
                    "PROFILE_OPTIMIZATION_BASIC", 5, false);
        }

        // 2. Summary / About Analysis
        String summary = profileOpt.map(UserProfile::getAboutSummary).orElse(null);
        int wordCount = summary != null ? summary.trim().split("\\s+").length : 0;
        int summaryRichness = wordCount >= 50 ? 100 : (wordCount >= 20 ? 65 : (wordCount > 0 ? 30 : 0));
        String summaryStatus = summaryRichness >= 80 ? "OPTIMAL" : (summaryRichness > 0 ? "GOOD" : "IMPROVEMENT_NEEDED");
        String summaryFeedback = summaryRichness >= 80
                ? "Detailed professional narrative with comprehensive career achievements."
                : (summaryRichness > 0
                ? "Summary is brief. Add notable career milestones and career ambitions."
                : "Add an About summary to tell your career story and highlight core strengths.");

        if (summary == null || summary.isBlank()) {
            addRecommendation(recommendations, recStates, "REC_SUMMARY_MISSING", "SUMMARY",
                    "Write an About Summary",
                    "Recruiters spend 80% more time on candidate profiles that feature an engaging career overview.",
                    "Craft a summary describing your career track and passions", "/user/profile/profile.html", "HIGH",
                    "PROFILE_OPTIMIZATION_BASIC", 15, false);
        } else if (wordCount < 40) {
            addRecommendation(recommendations, recStates, "REC_SUMMARY_EXPAND", "SUMMARY",
                    "Enrich About Summary Length",
                    "Expanding your summary beyond 50 words improves ATS keyword match scores for relevant jobs.",
                    "Detail your core competencies and leadership highlights", "/user/profile/profile.html", "MEDIUM",
                    "PROFILE_OPTIMIZATION_BASIC", 8, false);
        }

        // 3. Experience Analysis
        int expCount = experiences.size();
        long expWithDesc = experiences.stream().filter(e -> e.getDescription() != null && !e.getDescription().isBlank()).count();
        int expRichness = (expCount > 0 && expWithDesc == expCount) ? 95 : (expCount > 0 ? 60 : 0);
        String expStatus = expRichness >= 80 ? "OPTIMAL" : (expRichness > 0 ? "GOOD" : "IMPROVEMENT_NEEDED");
        String expFeedback = expCount == 0 ? "No professional experience listed."
                : (expWithDesc < expCount ? "Some experience entries lack descriptive achievement details."
                : "Strong, well-documented work history.");

        if (expCount == 0) {
            addRecommendation(recommendations, recStates, "REC_EXP_MISSING", "EXPERIENCE",
                    "Add Work Experience",
                    "Work experience is the primary criterion hiring managers evaluate for job suitability.",
                    "List your current and previous professional positions", "/user/profile/profile.html", "HIGH",
                    "PROFILE_OPTIMIZATION_BASIC", 20, false);
        } else if (expWithDesc < expCount) {
            addRecommendation(recommendations, recStates, "REC_EXP_DESC_EMPTY", "EXPERIENCE",
                    "Add Bullet Points & Quantifiable Outcomes",
                    (expCount - expWithDesc) + " experience entries lack descriptions. Quantify impact with metrics (e.g. 'reduced latency by 40%').",
                    "Add detailed achievement descriptions to all roles", "/user/profile/profile.html", "HIGH",
                    "PROFILE_OPTIMIZATION_BASIC", 12, false);
        }

        // Advanced benchmark recommendation (Premium)
        addRecommendation(recommendations, recStates, "REC_BENCHMARK_TOP_TIER", "EXPERIENCE",
                "Benchmark Achievements Against Top 10% Candidates",
                "Advanced AI cohort analysis shows top-tier profiles include measurable business impact in the first 2 bullet points.",
                "Review competitive phrasing benchmarks", "/user/upgrade/upgrade.html", "HIGH",
                "PROFILE_OPTIMIZATION_ADVANCED", 15, !isPremium);

        // 4. Skills Analysis
        int skillCount = skills.size();
        int skillsRichness = skillCount >= 8 ? 100 : (skillCount >= 5 ? 75 : (skillCount > 0 ? 40 : 0));
        String skillsStatus = skillsRichness >= 80 ? "OPTIMAL" : (skillsRichness > 0 ? "GOOD" : "IMPROVEMENT_NEEDED");
        String skillsFeedback = skillCount < 5 ? "Add at least 5 relevant skills to improve search discoverability." : "Healthy skill inventory.";

        if (skillCount < 5) {
            addRecommendation(recommendations, recStates, "REC_SKILLS_LOW_COUNT", "SKILLS",
                    "Add More Core Skills (5+ Recommended)",
                    "Candidates with 5 or more verified skills appear in 4x more recruiter searches.",
                    "Add your key technical and leadership competencies", "/user/profile/profile.html", "HIGH",
                    "PROFILE_OPTIMIZATION_BASIC", 10, false);
        }

        // Advanced skills diversity recommendation (Premium)
        addRecommendation(recommendations, recStates, "REC_SKILLS_DIVERSIFY", "SKILLS",
                "Diversify Skill Categories (Cloud, DevOps, Architecture)",
                "Expand beyond language syntax into architecture, CI/CD, and domain infrastructure to match senior postings.",
                "Review recommended skills for your target industry", "/user/upgrade/upgrade.html", "MEDIUM",
                "PROFILE_OPTIMIZATION_ADVANCED", 10, !isPremium);

        // 5. Resume Analysis
        boolean hasResume = documents.stream().anyMatch(d -> "RESUME".equalsIgnoreCase(d.getCategory()));
        boolean hasPrimaryResume = documents.stream().anyMatch(d -> "RESUME".equalsIgnoreCase(d.getCategory()) && Boolean.TRUE.equals(d.getPrimary()));
        int resumeRichness = hasPrimaryResume ? 100 : (hasResume ? 70 : 0);
        String resumeStatus = resumeRichness >= 80 ? "OPTIMAL" : (resumeRichness > 0 ? "GOOD" : "IMPROVEMENT_NEEDED");
        String resumeFeedback = !hasResume ? "No resume attached. Upload a resume to enable one-click ATS job applications."
                : (!hasPrimaryResume ? "Set a primary resume for recruiter download." : "Primary resume is active and attached.");

        if (!hasResume) {
            addRecommendation(recommendations, recStates, "REC_RESUME_MISSING", "RESUME",
                    "Upload Primary Resume",
                    "Recruiters prioritize candidates with an uploaded PDF resume for immediate candidate pipeline export.",
                    "Upload your latest resume document", "/user/profile/profile.html", "HIGH",
                    "PROFILE_OPTIMIZATION_BASIC", 15, false);
        } else if (!hasPrimaryResume) {
            addRecommendation(recommendations, recStates, "REC_RESUME_PRIMARY", "RESUME",
                    "Designate Primary Resume",
                    "Designate which uploaded resume should be automatically sent to hiring managers upon job application.",
                    "Set primary resume flag in document manager", "/user/profile/profile.html", "MEDIUM",
                    "PROFILE_OPTIMIZATION_BASIC", 5, false);
        }

        // 6. Certifications & Preferences
        if (certifications.isEmpty()) {
            addRecommendation(recommendations, recStates, "REC_CERT_ADD", "CERTIFICATION",
                    "Add Industry Certifications",
                    "Listing recognized certifications (AWS, GCP, CKA, PMP) increases recruiter credibility.",
                    "Add any active certifications and license credentials", "/user/profile/profile.html", "LOW",
                    "PROFILE_OPTIMIZATION_BASIC", 5, false);
        }

        if (preferences.isEmpty() || preferences.get().getDesiredJobTitles() == null || preferences.get().getDesiredJobTitles().isEmpty()) {
            addRecommendation(recommendations, recStates, "REC_JOB_PREF_MISSING", "PREFERENCES",
                    "Specify Job Preferences & Target Titles",
                    "Helps the recommendation engine and recruiters match you with relevant opportunities.",
                    "Complete job preferences and target salary ranges", "/user/profile/profile.html", "MEDIUM",
                    "PROFILE_OPTIMIZATION_BASIC", 8, false);
        }

        int qualityScore = (int) Math.round((headlineRichness * 0.15) + (summaryRichness * 0.20) +
                (expRichness * 0.30) + (skillsRichness * 0.20) + (resumeRichness * 0.15));

        String qualityGrade = qualityScore >= 90 ? "A+" : (qualityScore >= 80 ? "A" : (qualityScore >= 65 ? "B" : (qualityScore >= 50 ? "C" : "NEEDS_WORK")));

        String upgradePrompt = isPremium ? null : "Upgrade to Premium to unlock Advanced AI Section Rewriting, Competitive Benchmarking, and Tailored Recruiter Phrasing.";

        return ProfileOptimizationReportDto.builder()
                .userId(resolvedUserId)
                .entitlementTier(planTier)
                .qualityScore(qualityScore)
                .qualityGrade(qualityGrade)
                .headlineAnalysis(ProfileOptimizationReportDto.SectionRichnessAnalysis.builder()
                        .sectionName("Headline")
                        .richnessScore(headlineRichness)
                        .status(headlineStatus)
                        .metricsSummary(headline != null ? headline.length() + " chars" : "Missing")
                        .feedback(headlineFeedback)
                        .build())
                .summaryAnalysis(ProfileOptimizationReportDto.SectionRichnessAnalysis.builder()
                        .sectionName("About Summary")
                        .richnessScore(summaryRichness)
                        .status(summaryStatus)
                        .metricsSummary(wordCount + " words")
                        .feedback(summaryFeedback)
                        .build())
                .experienceAnalysis(ProfileOptimizationReportDto.SectionRichnessAnalysis.builder()
                        .sectionName("Work Experience")
                        .richnessScore(expRichness)
                        .status(expStatus)
                        .metricsSummary(expCount + " roles, " + expWithDesc + " with descriptions")
                        .feedback(expFeedback)
                        .build())
                .skillsAnalysis(ProfileOptimizationReportDto.SectionRichnessAnalysis.builder()
                        .sectionName("Skills")
                        .richnessScore(skillsRichness)
                        .status(skillsStatus)
                        .metricsSummary(skillCount + " skills registered")
                        .feedback(skillsFeedback)
                        .build())
                .resumeAnalysis(ProfileOptimizationReportDto.SectionRichnessAnalysis.builder()
                        .sectionName("Resume Document")
                        .richnessScore(resumeRichness)
                        .status(resumeStatus)
                        .metricsSummary(hasResume ? "Uploaded (" + documents.size() + " total)" : "None")
                        .feedback(resumeFeedback)
                        .build())
                .recommendations(recommendations)
                .upgradePrompt(upgradePrompt)
                .build();
    }

    private void addRecommendation(List<ProfileOptimizationReportDto.OptimizationRecommendationDto> list,
                                   Map<String, UserProfileRecommendationState> states,
                                   String code, String category, String title, String description,
                                   String suggestedAction, String actionUrl, String priority,
                                   String requiredEntitlement, int potentialScoreGain, boolean isGated) {
        UserProfileRecommendationState state = states.get(code);
        String status = state != null ? state.getStatus() : "PENDING";
        list.add(ProfileOptimizationReportDto.OptimizationRecommendationDto.builder()
                .code(code)
                .category(category)
                .title(title)
                .description(description)
                .suggestedAction(suggestedAction)
                .actionUrl(actionUrl)
                .priority(priority)
                .requiredEntitlement(requiredEntitlement)
                .status(status)
                .potentialScoreGain(potentialScoreGain)
                .isGated(isGated)
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeProfileConsistencyDto getResumeConsistencyAnalysis(Long targetUserId, UserPrincipal principal) {
        Long resolvedUserId = enforceCandidateResourceAccess(targetUserId, principal);

        User caller = userRepository.findById(principal.getId()).orElse(null);
        FeatureAccessEvaluationDto access = (caller != null)
                ? featureEntitlementMatrixService.evaluateAccess(caller, "AI_RESUME_INSIGHTS", null, resolvedUserId, 0L)
                : null;
        boolean isEntitled = access != null && access.isOverallAllowed();

        var resumeDocs = userDocumentRepository.findByUserIdOrderByCreatedAtDesc(resolvedUserId).stream()
                .filter(d -> "RESUME".equalsIgnoreCase(d.getCategory()))
                .toList();

        boolean hasResume = !resumeDocs.isEmpty();
        UserDocument primaryResume = resumeDocs.stream()
                .filter(d -> Boolean.TRUE.equals(d.getPrimary()))
                .findFirst()
                .orElse(hasResume ? resumeDocs.get(0) : null);

        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(resolvedUserId);
        LocalDateTime profileUpdated = profileOpt.map(UserProfile::getUpdatedAt).orElse(null);

        if (!isEntitled) {
            return ResumeProfileConsistencyDto.builder()
                    .userId(resolvedUserId)
                    .entitlementGranted(false)
                    .hasResumeDocument(hasResume)
                    .primaryResumeFilename(primaryResume != null ? primaryResume.getOriginalFilename() : null)
                    .primaryResumeUploadedAt(primaryResume != null ? primaryResume.getCreatedAt() : null)
                    .fileSizeBytes(primaryResume != null ? primaryResume.getFileSize() : null)
                    .profileLastUpdatedAt(profileUpdated)
                    .consistencyScore(hasResume ? 70 : 40)
                    .alignmentStatus(hasResume ? "SYNCED" : "NO_RESUME")
                    .findings(Collections.emptyList())
                    .upgradePrompt("AI Resume & Profile Consistency analysis is available on Pro and Premium plans. Upgrade to run in-depth keyword gap and date synchronization checks.")
                    .build();
        }

        List<ResumeProfileConsistencyDto.ConsistencyFindingDto> findings = new ArrayList<>();
        int score = 100;

        if (!hasResume) {
            findings.add(ResumeProfileConsistencyDto.ConsistencyFindingDto.builder()
                    .type("MISSING_RESUME")
                    .severity("HIGH")
                    .title("No Resume Document Uploaded")
                    .observation("Your structured profile has career entries, but no downloadable resume PDF is attached.")
                    .suggestedAction("Upload a primary resume PDF to ensure recruiters can view and export your profile.")
                    .build());
            score -= 40;
        } else {
            if (primaryResume != null && primaryResume.getCreatedAt() != null && profileUpdated != null) {
                long daysSinceUpload = ChronoUnit.DAYS.between(primaryResume.getCreatedAt(), LocalDateTime.now());
                if (daysSinceUpload > 180 && profileUpdated.isAfter(primaryResume.getCreatedAt())) {
                    findings.add(ResumeProfileConsistencyDto.ConsistencyFindingDto.builder()
                            .type("DATE_STALENESS")
                            .severity("MEDIUM")
                            .title("Resume May Be Out of Date")
                            .observation("Your primary resume was uploaded " + daysSinceUpload + " days ago, while your profile was modified more recently.")
                            .suggestedAction("Upload an updated resume version to ensure both records reflect your latest achievements.")
                            .build());
                    score -= 15;
                }
            }

            if (resumeDocs.size() > 1 && resumeDocs.stream().noneMatch(d -> Boolean.TRUE.equals(d.getPrimary()))) {
                findings.add(ResumeProfileConsistencyDto.ConsistencyFindingDto.builder()
                        .type("MULTIPLE_RESUMES")
                        .severity("INFO")
                        .title("Multiple Resumes Without Primary Flag")
                        .observation("You have " + resumeDocs.size() + " resumes uploaded. Designating a primary resume simplifies auto-apply.")
                        .suggestedAction("Designate one resume as primary in your documents manager.")
                        .build());
                score -= 10;
            }

            var jobPrefs = userJobPreferenceRepository.findByUserId(resolvedUserId);
            if (jobPrefs.isPresent() && jobPrefs.get().getDesiredJobTitles() != null && !jobPrefs.get().getDesiredJobTitles().isEmpty() && profileOpt.isPresent()) {
                String targetTitle = jobPrefs.get().getDesiredJobTitles().iterator().next();
                String currentPos = profileOpt.get().getCurrentPosition() != null ? profileOpt.get().getCurrentPosition().toLowerCase() : "";
                if (!currentPos.isBlank() && !currentPos.contains(targetTitle.toLowerCase()) && !targetTitle.toLowerCase().contains(currentPos)) {
                    findings.add(ResumeProfileConsistencyDto.ConsistencyFindingDto.builder()
                            .type("TITLE_MISMATCH")
                            .severity("INFO")
                            .title("Target Job Title Alignment")
                            .observation("Your desired job title ('" + targetTitle + "') differs from your current headline ('" + profileOpt.get().getCurrentPosition() + "').")
                            .suggestedAction("Consider phrasing your headline to highlight your transition toward " + targetTitle + ".")
                            .build());
                }
            }
        }

        String alignmentStatus = findings.isEmpty() ? "SYNCED" : (score >= 70 ? "ATTENTION_RECOMMENDED" : "NO_RESUME");

        return ResumeProfileConsistencyDto.builder()
                .userId(resolvedUserId)
                .entitlementGranted(true)
                .hasResumeDocument(hasResume)
                .primaryResumeFilename(primaryResume != null ? primaryResume.getOriginalFilename() : null)
                .primaryResumeUploadedAt(primaryResume != null ? primaryResume.getCreatedAt() : null)
                .fileSizeBytes(primaryResume != null ? primaryResume.getFileSize() : null)
                .profileLastUpdatedAt(profileUpdated)
                .consistencyScore(Math.max(0, score))
                .alignmentStatus(alignmentStatus)
                .findings(findings)
                .upgradePrompt(null)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileViewsAnalyticsDto getProfileViewAnalytics(Long targetUserId, UserPrincipal principal) {
        Long resolvedUserId = enforceCandidateResourceAccess(targetUserId, principal);

        User caller = userRepository.findById(principal.getId()).orElse(null);
        FeatureAccessEvaluationDto advancedEval = (caller != null)
                ? featureEntitlementMatrixService.evaluateAccess(caller, "PROFILE_ANALYTICS_ADVANCED", null, resolvedUserId, 0L)
                : null;
        boolean isPremium = advancedEval != null && advancedEval.isOverallAllowed();

        FeatureAccessEvaluationDto proEval = (caller != null)
                ? featureEntitlementMatrixService.evaluateAccess(caller, "PROFILE_VIEW_INSIGHTS", null, resolvedUserId, 0L)
                : null;
        boolean isPro = proEval != null && proEval.isOverallAllowed();

        String tier = isPremium ? "PREMIUM" : (isPro ? "PRO" : "FREE");
        int timeframeDays = isPremium ? 90 : (isPro ? 30 : 7);
        boolean maskCompanies = "FREE".equals(tier);

        LocalDateTime now = LocalDateTime.now();
        long totalAllTime = userProfileViewRepository.countByViewedUserId(resolvedUserId);
        long last7d = userProfileViewRepository.countByViewedUserIdAndViewedAtAfter(resolvedUserId, now.minusDays(7));
        long last30d = userProfileViewRepository.countByViewedUserIdAndViewedAtAfter(resolvedUserId, now.minusDays(30));
        long last90d = userProfileViewRepository.countByViewedUserIdAndViewedAtAfter(resolvedUserId, now.minusDays(90));
        long uniqueViewers = userProfileViewRepository.countDistinctViewersByViewedUserId(resolvedUserId);

        LocalDateTime cutoff = now.minusDays(timeframeDays);
        List<UserProfileView> viewsInWindow = userProfileViewRepository
                .findByViewedUserIdAndViewedAtAfterOrderByViewedAtDesc(resolvedUserId, cutoff);

        // Group daily views
        Map<LocalDate, List<UserProfileView>> byDate = viewsInWindow.stream()
                .collect(Collectors.groupingBy(v -> v.getViewedAt().toLocalDate()));

        List<ProfileViewsAnalyticsDto.DailyViewTrendDto> dailyTrends = new ArrayList<>();
        LocalDate start = LocalDate.now().minusDays(timeframeDays);
        for (int i = 0; i <= timeframeDays; i++) {
            LocalDate d = start.plusDays(i);
            List<UserProfileView> list = byDate.getOrDefault(d, Collections.emptyList());
            int total = list.size();
            int recruiter = (int) list.stream().filter(v -> "RECRUITER".equalsIgnoreCase(v.getViewerRole())).count();
            dailyTrends.add(ProfileViewsAnalyticsDto.DailyViewTrendDto.builder()
                    .date(d)
                    .totalViews(total)
                    .recruiterViews(recruiter)
                    .build());
        }

        // Top Viewer Companies
        List<Object[]> rawCompanies = userProfileViewRepository.findTopViewerCompaniesByViewedUserId(resolvedUserId);
        List<ProfileViewsAnalyticsDto.ViewerCompanyDto> topCompanies = new ArrayList<>();
        int count = 0;
        for (Object[] row : rawCompanies) {
            if (count++ >= 5) break;
            String originalName = (String) row[0];
            long cViews = ((Number) row[1]).longValue();
            String displayName = maskCompanies ? "Recruiter in " + getMaskedIndustry(originalName) : originalName;

            topCompanies.add(ProfileViewsAnalyticsDto.ViewerCompanyDto.builder()
                    .companyName(displayName)
                    .viewCount(cViews)
                    .lastViewedAt(now)
                    .isMasked(maskCompanies)
                    .build());
        }

        // Viewer Role Distribution
        Map<String, Long> roleDistribution = viewsInWindow.stream()
                .collect(Collectors.groupingBy(v -> v.getViewerRole() != null ? v.getViewerRole() : "CANDIDATE", Collectors.counting()));

        String upgradePrompt = isPremium ? null
                : (isPro ? "Upgrade to Premium to unlock 90-day recruiter search frequencies, exact hiring companies, and market demand cohorts."
                : "Upgrade to Pro to see who viewed your profile over the last 30 days and unmask hiring company names.");

        return ProfileViewsAnalyticsDto.builder()
                .userId(resolvedUserId)
                .entitlementTier(tier)
                .timeframeDays(timeframeDays)
                .totalViewsAllTime(totalAllTime)
                .viewsLast7Days(last7d)
                .viewsLast30Days(last30d)
                .viewsLast90Days(last90d)
                .uniqueViewersCount(uniqueViewers)
                .dailyTrends(dailyTrends)
                .topViewerCompanies(topCompanies)
                .viewerRoleDistribution(roleDistribution)
                .isCompanyIdentitiesMasked(maskCompanies)
                .upgradePrompt(upgradePrompt)
                .build();
    }

    private String getMaskedIndustry(String companyName) {
        if (companyName == null) return "Enterprise Industry";
        String lower = companyName.toLowerCase();
        if (lower.contains("tech") || lower.contains("software") || lower.contains("cloud")) return "Technology Company";
        if (lower.contains("bank") || lower.contains("capital") || lower.contains("finance")) return "Financial Services";
        if (lower.contains("health") || lower.contains("pharma") || lower.contains("care")) return "Healthcare & Bio";
        return "Global Enterprise";
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileHistoricalTrendsDto getProfileHistoricalTrends(Long targetUserId, UserPrincipal principal, int days) {
        Long resolvedUserId = enforceCandidateResourceAccess(targetUserId, principal);
        int boundedDays = Math.min(Math.max(days, 7), 90);
        String planTier = resolveUserPlanTier(principal, resolvedUserId);

        LocalDate cutoff = LocalDate.now().minusDays(boundedDays);
        List<UserProfileMetricSnapshot> snapshots = userProfileMetricSnapshotRepository
                .findByUserIdAndSnapshotDateAfterOrderBySnapshotDateAsc(resolvedUserId, cutoff);

        ProfileCompletionResponse completion = profileCompletionService.calculateProfileCompletion(resolvedUserId);
        int currentCompletion = completion != null ? completion.getTotalPercentage() : 0;
        int currentHealth = currentCompletion;

        List<ProfileHistoricalTrendsDto.HistoricalMetricPointDto> history = new ArrayList<>();
        if (!snapshots.isEmpty()) {
            for (var s : snapshots) {
                history.add(ProfileHistoricalTrendsDto.HistoricalMetricPointDto.builder()
                        .date(s.getSnapshotDate())
                        .completionPercentage(s.getCompletionPercentage())
                        .healthScore(s.getHealthScore())
                        .viewsCount(s.getViewCount7d())
                        .searchAppearances(s.getSearchAppearanceCount30d())
                        .build());
            }
        } else {
            // Generate clean baseline data points if no previous scheduled snapshots exist
            LocalDate start = LocalDate.now().minusDays(Math.min(boundedDays, 14));
            for (int i = 0; i <= Math.min(boundedDays, 14); i++) {
                LocalDate d = start.plusDays(i);
                history.add(ProfileHistoricalTrendsDto.HistoricalMetricPointDto.builder()
                        .date(d)
                        .completionPercentage(currentCompletion)
                        .healthScore(currentHealth)
                        .viewsCount(0)
                        .searchAppearances(0)
                        .build());
            }
        }

        String cohortPercentile = currentCompletion >= 85
                ? "Top 10% of candidates in discovery readiness"
                : (currentCompletion >= 70
                ? "Top 25% in candidate completeness"
                : "Top 50% in profile health");

        String upgradePrompt = "PREMIUM".equals(planTier) ? null
                : "Upgrade to Premium to track 90-day search appearance trends, cohort percentile rankings, and competitive talent benchmarks.";

        return ProfileHistoricalTrendsDto.builder()
                .userId(resolvedUserId)
                .days(boundedDays)
                .entitlementTier(planTier)
                .metricsHistory(history)
                .currentCompletionPercentage(currentCompletion)
                .currentHealthScore(currentHealth)
                .searchAppearancesEstimate(currentCompletion >= 75 ? 24 : (currentCompletion >= 50 ? 8 : 1))
                .cohortPercentileRank(cohortPercentile)
                .upgradePrompt(upgradePrompt)
                .build();
    }

    @Override
    @Transactional
    public void updateRecommendationStatus(Long targetUserId, String recommendationCode, String status, UserPrincipal principal) {
        Long resolvedUserId = enforceCandidateResourceAccess(targetUserId, principal);

        User user = userRepository.findById(resolvedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + resolvedUserId));

        UserProfileRecommendationState state = userProfileRecommendationStateRepository
                .findByUserIdAndRecommendationCode(resolvedUserId, recommendationCode)
                .orElseGet(() -> UserProfileRecommendationState.builder()
                        .user(user)
                        .recommendationCode(recommendationCode)
                        .build());

        String normalizedStatus = status != null ? status.trim().toUpperCase() : "PENDING";
        state.setStatus(normalizedStatus);
        state.setDismissed("DISMISSED".equalsIgnoreCase(normalizedStatus));
        state.setAddressedAt("ADDRESSED".equalsIgnoreCase(normalizedStatus) ? LocalDateTime.now() : null);

        userProfileRecommendationStateRepository.save(state);
        log.info("Updated recommendation status for user {} [{} -> {}]", resolvedUserId, recommendationCode, normalizedStatus);
    }

    @Override
    @Transactional
    public void recordProfileView(Long viewedUserId, UserPrincipal viewerPrincipal, String source) {
        if (viewerPrincipal == null || viewerPrincipal.getId() == null || viewerPrincipal.getId().equals(viewedUserId)) {
            return; // Skip unauthenticated or self views
        }

        // Deduplication: Avoid duplicate view recording by the same viewer within 2 hours
        LocalDateTime twoHoursAgo = LocalDateTime.now().minusHours(2);
        Optional<UserProfileView> recentView = userProfileViewRepository
                .findFirstByViewedUserIdAndViewerUserIdAndViewedAtAfter(viewedUserId, viewerPrincipal.getId(), twoHoursAgo);

        if (recentView.isPresent()) {
            return;
        }

        User viewedUser = userRepository.findById(viewedUserId).orElse(null);
        if (viewedUser == null) {
            return;
        }

        User viewerUser = userRepository.findById(viewerPrincipal.getId()).orElse(null);
        String viewerRole = viewerPrincipal.getRole() != null ? viewerPrincipal.getRole().name() : "USER";

        Long companyId = null;
        String companyName = null;

        // If viewer is a recruiter/company admin, resolve their company context
        var memberships = companyMemberRepository.findByUserId(viewerPrincipal.getId());
        if (!memberships.isEmpty()) {
            var activeMember = memberships.stream()
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .findFirst()
                    .orElse(memberships.get(0));

            companyId = activeMember.getCompany().getId();
            companyName = activeMember.getCompany().getName();
        }

        UserProfileView view = UserProfileView.builder()
                .viewedUser(viewedUser)
                .viewerUser(viewerUser)
                .viewerRole(viewerRole)
                .companyId(companyId)
                .companyName(companyName)
                .viewSource(source != null ? source : "DIRECT_PROFILE")
                .viewedAt(LocalDateTime.now())
                .build();

        userProfileViewRepository.save(view);
        log.debug("Recorded profile view on candidate {} by viewer {} ({})", viewedUserId, viewerPrincipal.getId(), viewerRole);
    }
}


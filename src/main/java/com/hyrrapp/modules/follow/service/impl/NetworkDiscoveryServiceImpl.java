package com.hyrrapp.modules.follow.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.NetworkRecommendationResponse;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.follow.service.NetworkDiscoveryService;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NetworkDiscoveryServiceImpl implements NetworkDiscoveryService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final CompanyRepository companyRepository;
    private final JobPostingRepository jobPostingRepository;
    private final FollowRepository followRepository;
    private final ProfileIdentityService profileIdentityService;
    private final com.hyrrapp.modules.follow.repository.BlockRepository blockRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.recommendation.service.RecommendationPreferenceService recommendationPreferenceService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository recommendationFeedbackRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NetworkRecommendationResponse> recommendPeople(
            UserPrincipal viewerPrincipal,
            String query,
            String skill,
            String industry,
            Pageable pageable) {

        Long viewerId = (viewerPrincipal != null) ? viewerPrincipal.getId() : null;

        // 1. Gather viewer signals if authenticated
        Set<String> viewerSkills = new HashSet<>();
        String viewerIndustry = null;
        Set<Long> followedUserIds = new HashSet<>();

        if (viewerId != null) {
            try {
                userSkillRepository.findByUserIdWithSkill(viewerId).forEach(us -> {
                    if (us.getSkill() != null && us.getSkill().getName() != null) {
                        viewerSkills.add(us.getSkill().getName().toLowerCase());
                    }
                });
            } catch (Exception e) {
                log.debug("Could not fetch viewer skills: {}", e.getMessage());
            }

            userProfileRepository.findByUserId(viewerId).ifPresent(p -> {
                // Ignore empty strings
            });

            followRepository.findByFollowerTypeAndFollowerIdAndTargetType(ProfileType.USER, viewerId, TargetType.USER)
                    .forEach(f -> followedUserIds.add(f.getTargetId()));
        }

        if (viewerId != null && recommendationPreferenceService != null) {
            com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto prefs = recommendationPreferenceService.getPreferences(viewerId);
            if (prefs != null && prefs.getExcludedCategories() != null && prefs.getExcludedCategories().contains("PEOPLE")) {
                return PageResponse.of(new org.springframework.data.domain.PageImpl<>(Collections.emptyList(), pageable, 0));
            }
        }

        Set<Long> blockedUserIds = new HashSet<>();
        if (viewerId != null && blockRepository != null) {
            blockedUserIds.addAll(blockRepository.findBlockedTargetIds(ProfileType.USER, viewerId, ProfileType.USER));
            blockedUserIds.addAll(blockRepository.findBlockerActorIds(ProfileType.USER, viewerId, ProfileType.USER));
        }

        if (viewerId != null && recommendationFeedbackRepository != null) {
            blockedUserIds.addAll(recommendationFeedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                    viewerId, com.hyrrapp.modules.recommendation.enums.RecommendationCategory.PEOPLE, com.hyrrapp.modules.recommendation.enums.FeedbackType.DISMISS));
            blockedUserIds.addAll(recommendationFeedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                    viewerId, com.hyrrapp.modules.recommendation.enums.RecommendationCategory.PEOPLE, com.hyrrapp.modules.recommendation.enums.FeedbackType.NOT_RELEVANT));
            blockedUserIds.addAll(recommendationFeedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                    viewerId, com.hyrrapp.modules.recommendation.enums.RecommendationCategory.PEOPLE, com.hyrrapp.modules.recommendation.enums.FeedbackType.NOT_INTERESTED));
        }

        // 2. Fetch candidates from database
        List<User> allUsers = userRepository.findAll().stream()
                .filter(u -> !u.isDeleted() && u.isActive())
                .filter(u -> viewerId == null || !u.getId().equals(viewerId)) // Exclude self
                .filter(u -> !followedUserIds.contains(u.getId())) // Exclude already followed
                .filter(u -> !blockedUserIds.contains(u.getId())) // Exclude blocked users (bidirectional)
                .collect(Collectors.toList());

        // Batch load user profiles
        Set<Long> userIds = allUsers.stream().map(User::getId).collect(Collectors.toSet());
        Map<Long, UserProfile> profilesByUserId = userProfileRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p, (p1, p2) -> p1));

        String qLower = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;
        String skillFilter = (skill != null && !skill.isBlank()) ? skill.trim().toLowerCase() : null;
        String indFilter = (industry != null && !industry.isBlank()) ? industry.trim().toLowerCase() : null;

        List<NetworkRecommendationResponse> ranked = new ArrayList<>();

        for (User u : allUsers) {
            UserProfile profile = profilesByUserId.get(u.getId());

            // Privacy check: publicVisibility must not be false
            if (profile != null && Boolean.FALSE.equals(profile.getPublicVisibility())) {
                continue;
            }

            String name = u.getName() != null && !u.getName().isBlank() ? u.getName() : "Professional Member";
            String headline = (profile != null && profile.getHeadline() != null) ? profile.getHeadline() : "Industry Specialist";
            String location = formatLocation(profile);
            String userIndustry = (profile != null && profile.getIndustry() != null) ? profile.getIndustry() : null;
            String avatarUrl = (profile != null) ? profile.getProfilePhotoUrl() : null;

            // Apply explicit query filters
            if (qLower != null) {
                boolean matchesName = name.toLowerCase().contains(qLower);
                boolean matchesHeadline = headline.toLowerCase().contains(qLower);
                if (!matchesName && !matchesHeadline) continue;
            }

            if (indFilter != null && (userIndustry == null || !userIndustry.toLowerCase().contains(indFilter))) {
                continue;
            }

            // Gather candidate skills
            List<String> candSkills = new ArrayList<>();
            try {
                candSkills = userSkillRepository.findByUserIdWithSkill(u.getId()).stream()
                        .map(us -> us.getSkill() != null ? us.getSkill().getName() : null)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList());
            } catch (Exception ignored) {}

            if (skillFilter != null) {
                boolean hasSkill = candSkills.stream().anyMatch(s -> s.toLowerCase().contains(skillFilter));
                if (!hasSkill) continue;
            }

            // Calculate deterministic recommendation score & explainable reason
            int score = 50; // base score
            List<String> matchHighlights = new ArrayList<>();
            String reason = "Recommended for your professional network";

            // Check skill matches with viewer
            long sharedSkillCount = candSkills.stream()
                    .filter(s -> viewerSkills.contains(s.toLowerCase()))
                    .count();

            if (sharedSkillCount > 0) {
                score += (int) (sharedSkillCount * 15);
                List<String> matched = candSkills.stream()
                        .filter(s -> viewerSkills.contains(s.toLowerCase()))
                        .limit(3)
                        .collect(Collectors.toList());
                matchHighlights.addAll(matched);
                reason = "Shares skills in " + String.join(", ", matched);
            } else if (viewerIndustry != null && userIndustry != null && viewerIndustry.equalsIgnoreCase(userIndustry)) {
                score += 25;
                matchHighlights.add(userIndustry);
                reason = "Active in " + userIndustry;
            } else if (!candSkills.isEmpty()) {
                matchHighlights.addAll(candSkills.stream().limit(3).collect(Collectors.toList()));
                reason = "Experienced in " + candSkills.get(0);
            }

            long followers = followRepository.countByTargetTypeAndTargetId(TargetType.USER, u.getId());

            if (viewerId != null && recommendationPreferenceService != null) {
                com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto prefs = recommendationPreferenceService.getPreferences(viewerId);
                if (prefs != null) {
                    if (prefs.getPreferredLocations() != null && location != null) {
                        for (String prefLoc : prefs.getPreferredLocations()) {
                            if (!prefLoc.isBlank() && location.toLowerCase().contains(prefLoc.toLowerCase())) {
                                score += 15;
                                matchHighlights.add("Preferred Location");
                                break;
                            }
                        }
                    }
                    if (prefs.getMinMatchScoreThreshold() != null && score < prefs.getMinMatchScoreThreshold()) {
                        continue;
                    }
                }
            }

            ranked.add(NetworkRecommendationResponse.builder()
                    .id(u.getId())
                    .profileType(ProfileType.USER)
                    .targetType(TargetType.USER)
                    .name(name)
                    .headline(headline)
                    .avatarUrl(avatarUrl)
                    .location(location)
                    .industry(userIndustry)
                    .followerCount(followers)
                    .isFollowing(false)
                    .matchHighlights(matchHighlights)
                    .recommendationReason(reason)
                    .score(score)
                    .build());
        }

        // Sort deterministically: highest score first, tie-break by ID
        ranked.sort((a, b) -> {
            int scoreCmp = Integer.compare(b.getScore(), a.getScore());
            return (scoreCmp != 0) ? scoreCmp : Long.compare(a.getId(), b.getId());
        });

        return paginate(ranked, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NetworkRecommendationResponse> recommendCompanies(
            UserPrincipal viewerPrincipal,
            String query,
            String industry,
            Pageable pageable) {

        Long viewerId = (viewerPrincipal != null) ? viewerPrincipal.getId() : null;

        // 1. Gather viewer signals
        Set<Long> followedCompanyIds = new HashSet<>();
        String viewerIndustry = null;

        if (viewerId != null) {
            followRepository.findByFollowerTypeAndFollowerIdAndTargetType(ProfileType.USER, viewerId, TargetType.COMPANY)
                    .forEach(f -> followedCompanyIds.add(f.getTargetId()));

            userProfileRepository.findByUserId(viewerId).ifPresent(p -> {
                // Viewer industry if present
            });
        }

        if (viewerId != null && recommendationPreferenceService != null) {
            com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto prefs = recommendationPreferenceService.getPreferences(viewerId);
            if (prefs != null && prefs.getExcludedCategories() != null && prefs.getExcludedCategories().contains("COMPANIES")) {
                return PageResponse.of(new org.springframework.data.domain.PageImpl<>(Collections.emptyList(), pageable, 0));
            }
        }

        Set<Long> blockedCompanyIds = new HashSet<>();
        if (viewerId != null && blockRepository != null) {
            blockedCompanyIds.addAll(blockRepository.findBlockedTargetIds(ProfileType.USER, viewerId, ProfileType.COMPANY));
        }

        if (viewerId != null && recommendationFeedbackRepository != null) {
            blockedCompanyIds.addAll(recommendationFeedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                    viewerId, com.hyrrapp.modules.recommendation.enums.RecommendationCategory.COMPANIES, com.hyrrapp.modules.recommendation.enums.FeedbackType.DISMISS));
            blockedCompanyIds.addAll(recommendationFeedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                    viewerId, com.hyrrapp.modules.recommendation.enums.RecommendationCategory.COMPANIES, com.hyrrapp.modules.recommendation.enums.FeedbackType.NOT_RELEVANT));
            blockedCompanyIds.addAll(recommendationFeedbackRepository.findTargetIdsByUserIdAndCategoryAndFeedbackType(
                    viewerId, com.hyrrapp.modules.recommendation.enums.RecommendationCategory.COMPANIES, com.hyrrapp.modules.recommendation.enums.FeedbackType.NOT_INTERESTED));
        }

        // 2. Fetch companies from database
        List<Company> allCompanies = companyRepository.findAll().stream()
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()))
                .filter(c -> !followedCompanyIds.contains(c.getId())) // Exclude already followed
                .filter(c -> !blockedCompanyIds.contains(c.getId())) // Exclude blocked companies
                .collect(Collectors.toList());

        String qLower = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;
        String indFilter = (industry != null && !industry.isBlank()) ? industry.trim().toLowerCase() : null;

        List<NetworkRecommendationResponse> ranked = new ArrayList<>();

        for (Company c : allCompanies) {
            String name = c.getName() != null ? c.getName() : "Enterprise Partner";
            String compIndustry = c.getIndustry() != null ? c.getIndustry() : "Technology";
            String headline = (c.getDescription() != null && !c.getDescription().isBlank()) ? c.getDescription() : compIndustry;
            if (headline.length() > 120) {
                headline = headline.substring(0, 117) + "...";
            }
            String location = formatCompanyLocation(c);

            if (qLower != null && !name.toLowerCase().contains(qLower) && !headline.toLowerCase().contains(qLower)) {
                continue;
            }

            if (indFilter != null && !compIndustry.toLowerCase().contains(indFilter)) {
                continue;
            }

            long activeJobs = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(c.getId(), "ACTIVE");
            long followers = followRepository.countByTargetTypeAndTargetId(TargetType.COMPANY, c.getId());

            int score = 50; // base score
            List<String> matchHighlights = new ArrayList<>();
            String reason = "Popular in " + compIndustry;

            if (activeJobs > 0) {
                score += (int) Math.min(30, activeJobs * 5);
                matchHighlights.add(activeJobs + " open role" + (activeJobs == 1 ? "" : "s"));
                reason = "Actively hiring for " + activeJobs + " open role" + (activeJobs == 1 ? "" : "s");
            }

            if (viewerIndustry != null && compIndustry.equalsIgnoreCase(viewerIndustry)) {
                score += 25;
                matchHighlights.add("Industry Match");
                reason = "Leading company in your industry (" + compIndustry + ")";
            }

            if (viewerId != null && recommendationPreferenceService != null) {
                com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto prefs = recommendationPreferenceService.getPreferences(viewerId);
                if (prefs != null) {
                    if (prefs.getPreferredLocations() != null && location != null) {
                        for (String prefLoc : prefs.getPreferredLocations()) {
                            if (!prefLoc.isBlank() && location.toLowerCase().contains(prefLoc.toLowerCase())) {
                                score += 15;
                                matchHighlights.add("Preferred Location");
                                break;
                            }
                        }
                    }
                    if (prefs.getMinMatchScoreThreshold() != null && score < prefs.getMinMatchScoreThreshold()) {
                        continue;
                    }
                }
            }

            ranked.add(NetworkRecommendationResponse.builder()
                    .id(c.getId())
                    .profileType(ProfileType.COMPANY)
                    .targetType(TargetType.COMPANY)
                    .name(name)
                    .headline(headline)
                    .avatarUrl(c.getLogoUrl())
                    .location(location)
                    .industry(compIndustry)
                    .followerCount(followers)
                    .isFollowing(false)
                    .matchHighlights(matchHighlights)
                    .recommendationReason(reason)
                    .score(score)
                    .build());
        }

        // Sort deterministically: highest score first, tie-break by ID
        ranked.sort((a, b) -> {
            int scoreCmp = Integer.compare(b.getScore(), a.getScore());
            return (scoreCmp != 0) ? scoreCmp : Long.compare(a.getId(), b.getId());
        });

        return paginate(ranked, pageable);
    }

    private String formatLocation(UserProfile p) {
        if (p == null) return "Global";
        StringBuilder sb = new StringBuilder();
        if (p.getCity() != null && !p.getCity().isBlank()) sb.append(p.getCity());
        if (p.getCountry() != null && !p.getCountry().isBlank()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(p.getCountry());
        }
        return sb.length() > 0 ? sb.toString() : "Global";
    }

    private String formatCompanyLocation(Company c) {
        if (c == null) return "Global";
        StringBuilder sb = new StringBuilder();
        if (c.getCity() != null && !c.getCity().isBlank()) sb.append(c.getCity());
        if (c.getCountry() != null && !c.getCountry().isBlank()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(c.getCountry());
        }
        return sb.length() > 0 ? sb.toString() : "Global";
    }

    private <T> PageResponse<T> paginate(List<T> items, Pageable pageable) {
        int page = pageable.getPageNumber();
        int size = pageable.getPageSize();
        int fromIndex = Math.min(page * size, items.size());
        int toIndex = Math.min(fromIndex + size, items.size());
        List<T> content = (fromIndex <= toIndex) ? items.subList(fromIndex, toIndex) : Collections.emptyList();

        org.springframework.data.domain.Page<T> p = new org.springframework.data.domain.PageImpl<>(content, pageable, items.size());
        return PageResponse.of(p);
    }
}

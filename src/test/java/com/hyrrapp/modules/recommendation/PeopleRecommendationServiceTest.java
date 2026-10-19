package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.BlockRepository;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.PeopleRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.PeopleRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CareerIntelligenceService;
import com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService;
import com.hyrrapp.modules.recommendation.service.RecommendationInterestSignalProvider;
import com.hyrrapp.modules.recommendation.service.RecommendationPreferenceService;
import com.hyrrapp.modules.recommendation.service.impl.PeopleRecommendationServiceImpl;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserJobPreferenceRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 14: People Recommendation Engine Tests")
class PeopleRecommendationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;

    @Mock
    private FollowRepository followRepository;

    @Mock
    private BlockRepository blockRepository;

    @Mock
    private RecommendationPreferenceService preferenceService;

    @Mock
    private RecommendationFeedbackRepository feedbackRepository;

    @Mock
    private RecommendationFeedbackService feedbackService;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private ObjectProvider<CareerIntelligenceService> careerIntelligenceServiceProvider;

    @Mock
    private ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider;

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RecommendationMapper recommendationMapper;
    private RecommendationConfigProperties configProperties;
    private ObjectMapper objectMapper;

    private PeopleRecommendationServiceImpl peopleRecommendationService;
    private UserPrincipal testPrincipal;
    private User testUser;

    @BeforeEach
    void setUp() {
        recommendationMapper = new RecommendationMapper();
        configProperties = new RecommendationConfigProperties();
        objectMapper = new ObjectMapper();

        testPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("seeker@hyrrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        testUser = User.builder()
                .id(100L)
                .email("seeker@hyrrapp.com")
                .firstName("David")
                .lastName("Kim")
                .role(Role.USER)
                .active(true)
                .build();

        peopleRecommendationService = new PeopleRecommendationServiceImpl(
                userRepository,
                userProfileRepository,
                userSkillRepository,
                jobPreferenceRepository,
                followRepository,
                blockRepository,
                preferenceService,
                feedbackRepository,
                feedbackService,
                securityValidator,
                recommendationMapper,
                careerIntelligenceServiceProvider,
                interestSignalProvider,
                cacheServiceProvider,
                redisKeyService,
                cacheInvalidationService,
                configProperties,
                objectMapper
        );
    }

    @Test
    @DisplayName("Should bar ADMIN principals from receiving people recommendations")
    void shouldBarAdminUsers() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        doThrow(new AccessDeniedException("Administrative accounts are restricted from recommendation feeds"))
                .when(securityValidator).assertUserNotAdmin(adminPrincipal);

        assertThatThrownBy(() -> peopleRecommendationService.getRecommendedPeople(adminPrincipal, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Administrative accounts are restricted");

        verify(securityValidator).assertUserNotAdmin(adminPrincipal);
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("Should return empty feed when PEOPLE category is globally disabled")
    void shouldReturnEmptyWhenDisabledGlobally() {
        configProperties.setPeopleEnabled(false);

        PageResponse<PeopleRecommendationDto> response =
                peopleRecommendationService.getRecommendedPeople(testPrincipal, PageRequest.of(0, 10));

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isEmpty();
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("Should return empty feed when user has excluded PEOPLE category in preferences")
    void shouldReturnEmptyWhenUserExcludedCategory() {
        RecommendationPreferencesDto prefs = RecommendationPreferencesDto.builder()
                .excludedCategories(List.of("PEOPLE"))
                .build();
        when(preferenceService.getPreferences(100L)).thenReturn(prefs);

        PageResponse<PeopleRecommendationDto> response =
                peopleRecommendationService.getRecommendedPeople(testPrincipal, PageRequest.of(0, 10));

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isEmpty();
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("Should recommend relevant professionals sharing skills and industry alignment")
    void shouldRecommendMatchingProfessionals() {
        // User profile and preferences
        UserProfile seekerProfile = UserProfile.builder()
                .id(1L)
                .user(testUser)
                .industry("Technology")
                .city("Hyderabad")
                .headline("Software Engineer")
                .build();
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(seekerProfile));

        UserJobPreference jobPref = UserJobPreference.builder()
                .id(1L)
                .user(testUser)
                .jobCategory("Technology")
                .desiredJobTitles(Set.of("Backend Engineer", "Java Developer"))
                .build();
        when(jobPreferenceRepository.findByUserId(100L)).thenReturn(Optional.of(jobPref));

        Skill javaSkill = Skill.builder().id(1L).name("Java").build();
        Skill springSkill = Skill.builder().id(2L).name("Spring Boot").build();
        UserSkill us1 = UserSkill.builder().id(1L).user(testUser).skill(javaSkill).build();
        UserSkill us2 = UserSkill.builder().id(2L).user(testUser).skill(springSkill).build();
        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(us1, us2));

        // Candidate 1: Peer engineer with Java & Spring Boot skills
        User peer = User.builder().id(201L).name("Sarah Lee").role(Role.USER).active(true).build();
        UserProfile peerProfile = UserProfile.builder().id(10L).user(peer).headline("Backend Developer").industry("Technology").publicVisibility(true).build();
        UserSkill peerSkill1 = UserSkill.builder().id(11L).user(peer).skill(javaSkill).build();
        UserSkill peerSkill2 = UserSkill.builder().id(12L).user(peer).skill(springSkill).build();

        // Candidate 2: Recruiter in Technology
        User recruiter = User.builder().id(202L).name("Marcus Vance").role(Role.RECRUITER).companyName("TalentFirst").active(true).build();
        UserProfile recruiterProfile = UserProfile.builder().id(20L).user(recruiter).headline("Lead Technical Recruiter").industry("Technology").publicVisibility(true).build();

        when(userRepository.findEligibleRecommendationUsers(anySet())).thenReturn(List.of(peer, recruiter));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(List.of(peerProfile, recruiterProfile));
        when(userSkillRepository.findByUserIdInWithSkill(anySet())).thenReturn(List.of(peerSkill1, peerSkill2));

        PageResponse<PeopleRecommendationDto> result =
                peopleRecommendationService.getRecommendedPeople(testPrincipal, PageRequest.of(0, 10));

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(2);

        PeopleRecommendationDto peerDto = result.getContent().stream().filter(p -> p.getUserId().equals(201L)).findFirst().orElseThrow();
        assertThat(peerDto.getName()).isEqualTo("Sarah Lee");
        assertThat(peerDto.getRole()).isEqualTo("USER");
        assertThat(peerDto.getSharedSkills()).contains("Java", "Spring Boot");
        assertThat(peerDto.getMatchScore()).isGreaterThan(70);
        assertThat(peerDto.getExplanation()).contains("Professional peer");

        PeopleRecommendationDto recruiterDto = result.getContent().stream().filter(p -> p.getUserId().equals(202L)).findFirst().orElseThrow();
        assertThat(recruiterDto.getName()).isEqualTo("Marcus Vance");
        assertThat(recruiterDto.getRole()).isEqualTo("RECRUITER");
        assertThat(recruiterDto.getCompanyName()).isEqualTo("TalentFirst");
        assertThat(recruiterDto.getExplanation()).contains("Active recruiter");
    }

    @Test
    @DisplayName("Should strictly exclude dismissed users (Module 10)")
    void shouldExcludeDismissedUsers() {
        when(feedbackService.getSuppressedTargetIds(100L, RecommendationCategory.PEOPLE))
                .thenReturn(Set.of(301L));

        User dismissedUser = User.builder().id(301L).name("Dismissed User").role(Role.USER).active(true).build();
        User cleanUser = User.builder().id(302L).name("Clean User").role(Role.USER).active(true).build();

        when(userRepository.findEligibleRecommendationUsers(anySet())).thenReturn(List.of(dismissedUser, cleanUser));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(Collections.emptyList());
        when(userSkillRepository.findByUserIdInWithSkill(anySet())).thenReturn(Collections.emptyList());

        PageResponse<PeopleRecommendationDto> result =
                peopleRecommendationService.getRecommendedPeople(testPrincipal, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getUserId()).isEqualTo(302L);
    }

    @Test
    @DisplayName("Should exclude blocked users bidirectionally")
    void shouldExcludeBlockedUsers() {
        when(blockRepository.findBlockedTargetIds(any(), eq(100L), any())).thenReturn(List.of(401L));
        when(blockRepository.findBlockerActorIds(any(), eq(100L), any())).thenReturn(List.of(402L));

        User blockedByUser = User.builder().id(401L).name("Blocked By Me").role(Role.USER).active(true).build();
        User blockedMe = User.builder().id(402L).name("Blocked Me").role(Role.USER).active(true).build();
        User validUser = User.builder().id(403L).name("Valid Peer").role(Role.USER).active(true).build();

        when(userRepository.findEligibleRecommendationUsers(anySet())).thenReturn(List.of(blockedByUser, blockedMe, validUser));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(Collections.emptyList());
        when(userSkillRepository.findByUserIdInWithSkill(anySet())).thenReturn(Collections.emptyList());

        PageResponse<PeopleRecommendationDto> result =
                peopleRecommendationService.getRecommendedPeople(testPrincipal, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getUserId()).isEqualTo(403L);
    }

    @Test
    @DisplayName("Should filter by categoryFilter RECRUITERS accurately")
    void shouldFilterByRecruitersCategory() {
        User dev = User.builder().id(501L).name("Dev User").role(Role.USER).active(true).build();
        User recruiter = User.builder().id(502L).name("Recruiter User").role(Role.RECRUITER).active(true).build();

        when(userRepository.findEligibleRecommendationUsers(Set.of(Role.RECRUITER))).thenReturn(List.of(recruiter));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(Collections.emptyList());
        when(userSkillRepository.findByUserIdInWithSkill(anySet())).thenReturn(Collections.emptyList());

        PeopleRecommendationRequest request = PeopleRecommendationRequest.builder()
                .categoryFilter("RECRUITERS")
                .build();

        PageResponse<PeopleRecommendationDto> result =
                peopleRecommendationService.getRecommendedPeople(testPrincipal, request, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getUserId()).isEqualTo(502L);
        assertThat(result.getContent().get(0).getRole()).isEqualTo("RECRUITER");
    }

    @Test
    @DisplayName("Should exclude profiles with publicVisibility == false")
    void shouldExcludePrivateProfiles() {
        User privateUser = User.builder().id(601L).name("Private User").role(Role.USER).active(true).build();
        UserProfile privateProfile = UserProfile.builder().id(60L).user(privateUser).publicVisibility(false).build();

        User publicUser = User.builder().id(602L).name("Public User").role(Role.USER).active(true).build();
        UserProfile publicProfile = UserProfile.builder().id(61L).user(publicUser).publicVisibility(true).build();

        when(userRepository.findEligibleRecommendationUsers(anySet())).thenReturn(List.of(privateUser, publicUser));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(List.of(privateProfile, publicProfile));
        when(userSkillRepository.findByUserIdInWithSkill(anySet())).thenReturn(Collections.emptyList());

        PageResponse<PeopleRecommendationDto> result =
                peopleRecommendationService.getRecommendedPeople(testPrincipal, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getUserId()).isEqualTo(602L);
    }

    @Test
    @DisplayName("Should handle missing profile attributes gracefully without NPE")
    void shouldHandleMissingAttributes() {
        User bareUser = User.builder().id(701L).name("Bare Minimum User").role(Role.USER).active(true).build();

        when(userRepository.findEligibleRecommendationUsers(anySet())).thenReturn(List.of(bareUser));
        when(userProfileRepository.findByUserIdIn(anySet())).thenReturn(Collections.emptyList());
        when(userSkillRepository.findByUserIdInWithSkill(anySet())).thenReturn(Collections.emptyList());

        PageResponse<PeopleRecommendationDto> result =
                peopleRecommendationService.getRecommendedPeople(testPrincipal, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        PeopleRecommendationDto dto = result.getContent().get(0);
        assertThat(dto.getUserId()).isEqualTo(701L);
        assertThat(dto.getName()).isEqualTo("Bare Minimum User");
        assertThat(dto.getMatchScore()).isBetween(0, 100);
        assertThat(dto.getExplanation()).isNotBlank();
    }
}

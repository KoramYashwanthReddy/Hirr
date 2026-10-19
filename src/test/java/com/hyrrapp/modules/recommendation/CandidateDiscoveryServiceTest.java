package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.response.CandidateDiscoveryContextDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateDiscoveryService;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.recommendation.service.impl.CandidateDiscoveryServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Recommendation Engine - Module 17: Candidate Discovery Service Tests")
class CandidateDiscoveryServiceTest {

    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private RecommendationConfigService configService;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private RecommendationFeedbackRepository feedbackRepository;
    @Mock
    private CandidateJobMatchingService matchingService;
    @Mock
    private CacheService cacheService;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private CandidateDiscoveryService discoveryService;

    private UserPrincipal recruiterPrincipal;
    private Company testCompany;
    private CompanyMember activeMembership;
    private JobPosting testJob;

    private User candidateUser1;
    private User candidateUser2;
    private UserProfile profile1;
    private UserProfile profile2;

    @BeforeEach
    void setUp() {
        discoveryService = new CandidateDiscoveryServiceImpl(
                securityValidator,
                configService,
                companyMemberRepository,
                jobPostingRepository,
                userRepository,
                userProfileRepository,
                feedbackRepository,
                matchingService,
                cacheService,
                redisKeyService,
                cacheInvalidationService
        );

        when(configService.isEngineEnabled(any())).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.CANDIDATES), any())).thenReturn(true);
        when(redisKeyService.getCandidateDiscoveryKey(anyLong(), any(), any(), anyString(), anyInt(), anyInt()))
                .thenReturn("test:rec:cand:disc:key");

        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        testCompany = Company.builder()
                .id(10L)
                .name("Acme Corporation")
                .domain("acme.com")
                .build();

        activeMembership = CompanyMember.builder()
                .id(50L)
                .company(testCompany)
                .user(User.builder().id(100L).email("recruiter@acme.com").role(Role.RECRUITER).build())
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyMemberRepository.findByUserId(100L))
                .thenReturn(List.of(activeMembership));

        testJob = JobPosting.builder()
                .id(1L)
                .companyId(10L)
                .company("Acme Corporation")
                .title("Senior Java Developer")
                .status("ACTIVE")
                .skills("Java, Spring Boot, PostgreSQL, Docker")
                .location("Hyderabad")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .build();

        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(testJob));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of(testJob));

        candidateUser1 = User.builder().id(201L).name("Candidate One").role(Role.USER).active(true).build();
        candidateUser2 = User.builder().id(202L).name("Candidate Two").role(Role.USER).active(true).build();

        profile1 = UserProfile.builder()
                .user(candidateUser1)
                .headline("Java Backend Engineer")
                .city("Hyderabad")
                .publicVisibility(true)
                .build();

        profile2 = UserProfile.builder()
                .user(candidateUser2)
                .headline("Full Stack Engineer")
                .city("Bangalore")
                .publicVisibility(true)
                .build();

        Page<User> candidatePage = new PageImpl<>(List.of(candidateUser1, candidateUser2));
        when(userRepository.findByRoleInAndActiveTrue(eq(List.of(Role.USER)), any(Pageable.class)))
                .thenReturn(candidatePage);

        when(userProfileRepository.findByUserIdIn(anySet()))
                .thenReturn(List.of(profile1, profile2));
    }

    @Test
    @DisplayName("discoverCandidates - Job-specific discovery ranks candidates via Module 16 matching engine")
    void discoverCandidates_JobSpecific_Success() {
        CandidateRecommendationDto matchDto1 = CandidateRecommendationDto.builder()
                .id("201")
                .candidateId(201L)
                .fullName("Candidate One")
                .headline("Java Backend Engineer")
                .location("Hyderabad")
                .yearsOfExperience(4.5)
                .compatibilityScore(92.0)
                .compatibilityLevel("EXCELLENT_MATCH")
                .verifiedSkills(List.of("Java", "Spring Boot"))
                .matchedSkills(List.of("Java", "Spring Boot"))
                .hasApplied(false)
                .build();

        CandidateRecommendationDto matchDto2 = CandidateRecommendationDto.builder()
                .id("202")
                .candidateId(202L)
                .fullName("Candidate Two")
                .headline("Full Stack Engineer")
                .location("Bangalore")
                .yearsOfExperience(2.0)
                .compatibilityScore(74.0)
                .compatibilityLevel("STRONG_MATCH")
                .verifiedSkills(List.of("Java", "React"))
                .matchedSkills(List.of("Java"))
                .hasApplied(true)
                .build();

        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(1L), eq(201L))).thenReturn(matchDto1);
        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(1L), eq(202L))).thenReturn(matchDto2);

        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(1L)
                .build();

        PageResponse<CandidateRecommendationDto> response = discoveryService.discoverCandidates(
                recruiterPrincipal,
                filter,
                PageRequest.of(0, 10)
        );

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(2);
        assertThat(response.getContent().get(0).getCandidateId()).isEqualTo(201L);
        assertThat(response.getContent().get(0).getCompatibilityScore()).isEqualTo(92.0);
        assertThat(response.getContent().get(1).getCandidateId()).isEqualTo(202L);

        verify(securityValidator).assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, recruiterPrincipal);
        verify(securityValidator).assertCompanyRecruiterAccess(recruiterPrincipal, 10L);
    }

    @Test
    @DisplayName("discoverCandidates - Excludes candidates dismissed by recruiter")
    void discoverCandidates_ExcludesSuppressedCandidates() {
        when(feedbackRepository.findActiveSuppressedTargetIds(eq(100L), eq(RecommendationCategory.CANDIDATES), any(), any()))
                .thenReturn(List.of(201L));

        CandidateRecommendationDto matchDto2 = CandidateRecommendationDto.builder()
                .id("202")
                .candidateId(202L)
                .fullName("Candidate Two")
                .compatibilityScore(80.0)
                .compatibilityLevel("STRONG_MATCH")
                .build();

        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(1L), eq(202L))).thenReturn(matchDto2);

        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder().jobId(1L).build();
        PageResponse<CandidateRecommendationDto> response = discoveryService.discoverCandidates(
                recruiterPrincipal,
                filter,
                PageRequest.of(0, 10)
        );

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getCandidateId()).isEqualTo(202L);
        verify(matchingService, never()).evaluateCandidateForJob(any(), any(), eq(201L));
    }

    @Test
    @DisplayName("discoverCandidates - Filters by minScore threshold")
    void discoverCandidates_FiltersByMinScore() {
        CandidateRecommendationDto matchDto1 = CandidateRecommendationDto.builder()
                .id("201")
                .candidateId(201L)
                .fullName("Candidate One")
                .compatibilityScore(90.0)
                .compatibilityLevel("EXCELLENT_MATCH")
                .build();

        CandidateRecommendationDto matchDto2 = CandidateRecommendationDto.builder()
                .id("202")
                .candidateId(202L)
                .fullName("Candidate Two")
                .compatibilityScore(65.0)
                .compatibilityLevel("MODERATE_MATCH")
                .build();

        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(1L), eq(201L))).thenReturn(matchDto1);
        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(1L), eq(202L))).thenReturn(matchDto2);

        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(1L)
                .minScore(80.0)
                .build();

        PageResponse<CandidateRecommendationDto> response = discoveryService.discoverCandidates(
                recruiterPrincipal,
                filter,
                PageRequest.of(0, 10)
        );

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getCandidateId()).isEqualTo(201L);
    }

    @Test
    @DisplayName("discoverCandidates - Filters by location and application status")
    void discoverCandidates_FiltersByLocationAndHasApplied() {
        CandidateRecommendationDto matchDto1 = CandidateRecommendationDto.builder()
                .id("201")
                .candidateId(201L)
                .fullName("Candidate One")
                .location("Hyderabad, India")
                .hasApplied(false)
                .compatibilityScore(85.0)
                .build();

        CandidateRecommendationDto matchDto2 = CandidateRecommendationDto.builder()
                .id("202")
                .candidateId(202L)
                .fullName("Candidate Two")
                .location("Bangalore, India")
                .hasApplied(true)
                .compatibilityScore(82.0)
                .build();

        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(1L), eq(201L))).thenReturn(matchDto1);
        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(1L), eq(202L))).thenReturn(matchDto2);

        // Filter: location Hyderabad and hasApplied = false
        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(1L)
                .location("Hyderabad")
                .hasApplied(false)
                .build();

        PageResponse<CandidateRecommendationDto> response = discoveryService.discoverCandidates(
                recruiterPrincipal,
                filter,
                PageRequest.of(0, 10)
        );

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getCandidateId()).isEqualTo(201L);
    }

    @Test
    @DisplayName("discoverCandidates - Excludes candidates with restricted public visibility")
    void discoverCandidates_ExcludesPrivateVisibilityCandidates() {
        profile1.setPublicVisibility(false);

        CandidateRecommendationDto matchDto2 = CandidateRecommendationDto.builder()
                .id("202")
                .candidateId(202L)
                .fullName("Candidate Two")
                .compatibilityScore(75.0)
                .build();

        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(1L), eq(202L))).thenReturn(matchDto2);

        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder().jobId(1L).build();
        PageResponse<CandidateRecommendationDto> response = discoveryService.discoverCandidates(
                recruiterPrincipal,
                filter,
                PageRequest.of(0, 10)
        );

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getCandidateId()).isEqualTo(202L);
        verify(matchingService, never()).evaluateCandidateForJob(any(), any(), eq(201L));
    }

    @Test
    @DisplayName("dismissCandidate - Persists dismiss feedback and invalidates discovery cache")
    void dismissCandidate_Success() {
        CandidateDismissalRequest request = CandidateDismissalRequest.builder()
                .reason("NOT_A_FIT")
                .notes("Does not meet senior requirements")
                .jobId(1L)
                .build();

        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(100L, RecommendationCategory.CANDIDATES, 201L))
                .thenReturn(Optional.empty());

        discoveryService.dismissCandidate(recruiterPrincipal, 201L, request);

        verify(feedbackRepository).save(argThat(f ->
                f.getUserId().equals(100L) &&
                f.getTargetId().equals(201L) &&
                f.getCategory() == RecommendationCategory.CANDIDATES &&
                f.getFeedbackType() == FeedbackType.DISMISS &&
                f.getReason().startsWith("NOT_A_FIT")
        ));
        verify(cacheInvalidationService).invalidateCandidateDiscovery(10L);
    }

    @Test
    @DisplayName("undoDismissCandidate - Removes dismissal and invalidates cache")
    void undoDismissCandidate_Success() {
        discoveryService.undoDismissCandidate(recruiterPrincipal, 201L);

        verify(feedbackRepository).deleteByUserIdAndCategoryAndTargetId(100L, RecommendationCategory.CANDIDATES, 201L);
        verify(cacheInvalidationService).invalidateCandidateDiscovery(10L);
    }

    @Test
    @DisplayName("getDiscoveryContext - Resolves recruiter company details and active job requisitions")
    void getDiscoveryContext_Success() {
        CandidateDiscoveryContextDto context = discoveryService.getDiscoveryContext(recruiterPrincipal);

        assertThat(context).isNotNull();
        assertThat(context.getCompanyId()).isEqualTo(10L);
        assertThat(context.getCompanyName()).isEqualTo("Acme Corporation");
        assertThat(context.getActiveJobs()).hasSize(1);
        assertThat(context.getActiveJobs().get(0).getTitle()).isEqualTo("Senior Java Developer");
    }

    @Test
    @DisplayName("discoverCandidates - Throws AccessDeniedException when caller is not member of any company")
    void discoverCandidates_NoCompany_ThrowsAccessDenied() {
        when(companyMemberRepository.findByUserId(100L)).thenReturn(Collections.emptyList());

        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder().build();

        assertThatThrownBy(() -> discoveryService.discoverCandidates(recruiterPrincipal, filter, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("saveCandidate - Persists save feedback and invalidates discovery cache")
    void saveCandidate_Success() {
        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(100L, RecommendationCategory.CANDIDATES, 201L))
                .thenReturn(Optional.empty());

        discoveryService.saveCandidate(recruiterPrincipal, 201L, 1L);

        verify(feedbackRepository).save(argThat(f ->
                f.getUserId().equals(100L) &&
                f.getTargetId().equals(201L) &&
                f.getCategory() == RecommendationCategory.CANDIDATES &&
                f.getFeedbackType() == FeedbackType.SAVE
        ));
        verify(cacheInvalidationService).invalidateCandidateDiscovery(10L);
    }

    @Test
    @DisplayName("unsaveCandidate - Deletes save feedback and invalidates discovery cache")
    void unsaveCandidate_Success() {
        RecommendationFeedback existingSave = RecommendationFeedback.builder()
                .userId(100L)
                .category(RecommendationCategory.CANDIDATES)
                .targetId(201L)
                .feedbackType(FeedbackType.SAVE)
                .active(true)
                .build();

        when(feedbackRepository.findByUserIdAndCategoryAndTargetId(100L, RecommendationCategory.CANDIDATES, 201L))
                .thenReturn(Optional.of(existingSave));

        discoveryService.unsaveCandidate(recruiterPrincipal, 201L);

        verify(feedbackRepository).delete(existingSave);
        verify(cacheInvalidationService).invalidateCandidateDiscovery(10L);
    }

    @Test
    @DisplayName("getSavedCandidates - Returns shortlisted candidates with isSaved true")
    void getSavedCandidates_Success() {
        RecommendationFeedback saveFeedback = RecommendationFeedback.builder()
                .userId(100L)
                .category(RecommendationCategory.CANDIDATES)
                .targetId(201L)
                .feedbackType(FeedbackType.SAVE)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();

        when(feedbackRepository.findByUserIdAndCategoryAndFeedbackType(100L, RecommendationCategory.CANDIDATES, FeedbackType.SAVE))
                .thenReturn(List.of(saveFeedback));

        CandidateRecommendationDto matchDto = CandidateRecommendationDto.builder()
                .id("201")
                .candidateId(201L)
                .fullName("Priya Sharma")
                .compatibilityScore(90.0)
                .build();

        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(1L), eq(201L)))
                .thenReturn(matchDto);

        PageResponse<CandidateRecommendationDto> response = discoveryService.getSavedCandidates(
                recruiterPrincipal,
                PageRequest.of(0, 10)
        );

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getCandidateId()).isEqualTo(201L);
        assertThat(response.getContent().get(0).getIsSaved()).isTrue();
    }
}

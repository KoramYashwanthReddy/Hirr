package com.hyrrapp.modules.follow.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.NetworkRecommendationResponse;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.follow.service.impl.NetworkDiscoveryServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NetworkDiscoveryServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private FollowRepository followRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private ProfileIdentityService profileIdentityService;

    @Mock
    private com.hyrrapp.modules.follow.repository.BlockRepository blockRepository;

    @InjectMocks
    private NetworkDiscoveryServiceImpl discoveryService;

    private User requester;
    private UserPrincipal requesterPrincipal;
    private User candidate1;
    private User candidate2;
    private User candidatePrivate;
    private Company company1;
    private Company company2;

    @BeforeEach
    void setUp() {
        requester = User.builder()
                .id(1L)
                .email("requester@example.com")
                .firstName("Alice")
                .lastName("Smith")
                .name("Alice Smith")
                .active(true)
                .deleted(false)
                .build();

        requesterPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("requester@example.com")
                .build();

        candidate1 = User.builder()
                .id(2L)
                .email("bob@example.com")
                .firstName("Bob")
                .lastName("Jones")
                .name("Bob Jones")
                .active(true)
                .deleted(false)
                .build();

        candidate2 = User.builder()
                .id(3L)
                .email("charlie@example.com")
                .firstName("Charlie")
                .lastName("Brown")
                .name("Charlie Brown")
                .active(true)
                .deleted(false)
                .build();

        candidatePrivate = User.builder()
                .id(4L)
                .email("private@example.com")
                .firstName("Secret")
                .lastName("Agent")
                .name("Secret Agent")
                .active(true)
                .deleted(false)
                .build();

        company1 = Company.builder()
                .id(10L)
                .name("Acme Tech")
                .industry("Software")
                .city("San Francisco")
                .country("USA")
                .status("ACTIVE")
                .deleted(false)
                .build();

        company2 = Company.builder()
                .id(20L)
                .name("Beta Corp")
                .industry("Finance")
                .city("New York")
                .country("USA")
                .status("ACTIVE")
                .deleted(false)
                .build();
    }

    @Test
    @DisplayName("Should recommend eligible people and exclude requester and already-followed profiles")
    void testRecommendPeople_excludesSelfAndFollowed() {
        // Requester has skill "Java"
        Skill javaSkill = new Skill();
        javaSkill.setName("Java");
        UserSkill requesterSkill = new UserSkill();
        requesterSkill.setUser(requester);
        requesterSkill.setSkill(javaSkill);

        when(userSkillRepository.findByUserIdWithSkill(1L)).thenReturn(List.of(requesterSkill));
        when(userProfileRepository.findByUserId(1L)).thenReturn(Optional.empty());

        // Requester is already following candidate 2
        Follow follow3 = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(1L)
                .targetType(TargetType.USER)
                .targetId(3L)
                .build();
        when(followRepository.findByFollowerTypeAndFollowerIdAndTargetType(ProfileType.USER, 1L, TargetType.USER))
                .thenReturn(List.of(follow3));

        // Candidate 1 profile is public with skill "Java"
        UserProfile c1Profile = new UserProfile();
        c1Profile.setUser(candidate1);
        c1Profile.setHeadline("Backend Java Developer");
        c1Profile.setCity("Seattle");
        c1Profile.setCountry("USA");
        c1Profile.setPublicVisibility(true);

        UserSkill c1Skill = new UserSkill();
        c1Skill.setUser(candidate1);
        c1Skill.setSkill(javaSkill);

        // Candidate private profile
        UserProfile privateProfile = new UserProfile();
        privateProfile.setUser(candidatePrivate);
        privateProfile.setPublicVisibility(false);

        when(userRepository.findAll()).thenReturn(List.of(requester, candidate1, candidate2, candidatePrivate));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(c1Profile, privateProfile));
        when(userSkillRepository.findByUserIdWithSkill(2L)).thenReturn(List.of(c1Skill));
        when(followRepository.countByTargetTypeAndTargetId(TargetType.USER, 2L)).thenReturn(15L);

        PageResponse<NetworkRecommendationResponse> results = discoveryService.recommendPeople(
                requesterPrincipal, null, null, null, PageRequest.of(0, 10));

        assertThat(results).isNotNull();
        assertThat(results.getContent()).hasSize(1);

        NetworkRecommendationResponse rec = results.getContent().get(0);
        assertThat(rec.getId()).isEqualTo(2L);
        assertThat(rec.getName()).isEqualTo("Bob Jones");
        assertThat(rec.getFollowerCount()).isEqualTo(15L);
        assertThat(rec.getMatchHighlights()).contains("Java");
        assertThat(rec.getRecommendationReason()).contains("Shares skills in Java");
        assertThat(rec.getScore()).isGreaterThan(50);
    }

    @Test
    @DisplayName("Should exclude private profiles from people recommendations")
    void testRecommendPeople_excludesPrivateProfiles() {
        when(userSkillRepository.findByUserIdWithSkill(1L)).thenReturn(Collections.emptyList());
        when(userProfileRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(followRepository.findByFollowerTypeAndFollowerIdAndTargetType(ProfileType.USER, 1L, TargetType.USER))
                .thenReturn(Collections.emptyList());

        UserProfile privateProfile = new UserProfile();
        privateProfile.setUser(candidatePrivate);
        privateProfile.setPublicVisibility(false);

        when(userRepository.findAll()).thenReturn(List.of(candidatePrivate));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(privateProfile));

        PageResponse<NetworkRecommendationResponse> results = discoveryService.recommendPeople(
                requesterPrincipal, null, null, null, PageRequest.of(0, 10));

        assertThat(results.getContent()).isEmpty();
    }

    @Test
    @DisplayName("Should recommend eligible companies and exclude already-followed companies")
    void testRecommendCompanies_excludesFollowed() {
        // Requester follows company 2
        Follow followComp2 = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(1L)
                .targetType(TargetType.COMPANY)
                .targetId(20L)
                .build();
        when(followRepository.findByFollowerTypeAndFollowerIdAndTargetType(ProfileType.USER, 1L, TargetType.COMPANY))
                .thenReturn(List.of(followComp2));
        when(userProfileRepository.findByUserId(1L)).thenReturn(Optional.empty());

        when(companyRepository.findAll()).thenReturn(List.of(company1, company2));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "ACTIVE")).thenReturn(3L);
        when(followRepository.countByTargetTypeAndTargetId(TargetType.COMPANY, 10L)).thenReturn(42L);

        PageResponse<NetworkRecommendationResponse> results = discoveryService.recommendCompanies(
                requesterPrincipal, null, null, PageRequest.of(0, 10));

        assertThat(results).isNotNull();
        assertThat(results.getContent()).hasSize(1);

        NetworkRecommendationResponse rec = results.getContent().get(0);
        assertThat(rec.getId()).isEqualTo(10L);
        assertThat(rec.getName()).isEqualTo("Acme Tech");
        assertThat(rec.getFollowerCount()).isEqualTo(42L);
        assertThat(rec.getMatchHighlights()).contains("3 open roles");
        assertThat(rec.getRecommendationReason()).contains("Actively hiring for 3 open roles");
    }

    @Test
    @DisplayName("Fallback discovery returns eligible profiles deterministically even without authenticated viewer")
    void testFallbackDiscovery_unauthenticated() {
        UserProfile c1Profile = new UserProfile();
        c1Profile.setUser(candidate1);
        c1Profile.setHeadline("Frontend Architect");
        c1Profile.setPublicVisibility(true);

        when(userRepository.findAll()).thenReturn(List.of(candidate1));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(c1Profile));
        when(userSkillRepository.findByUserIdWithSkill(2L)).thenReturn(Collections.emptyList());
        when(followRepository.countByTargetTypeAndTargetId(TargetType.USER, 2L)).thenReturn(0L);

        PageResponse<NetworkRecommendationResponse> results = discoveryService.recommendPeople(
                null, null, null, null, PageRequest.of(0, 10));

        assertThat(results.getContent()).hasSize(1);
        assertThat(results.getContent().get(0).getName()).isEqualTo("Bob Jones");
        assertThat(results.getContent().get(0).getRecommendationReason()).isEqualTo("Recommended for your professional network");
    }
}

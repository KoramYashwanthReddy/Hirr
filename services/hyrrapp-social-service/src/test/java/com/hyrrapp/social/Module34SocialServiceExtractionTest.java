package com.hyrrapp.social;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.social.domain.ProfileIdentity;
import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.dto.*;
import com.hyrrapp.social.entity.Block;
import com.hyrrapp.social.entity.Follow;
import com.hyrrapp.social.entity.SocialOutboxEvent;
import com.hyrrapp.social.entity.TargetType;
import com.hyrrapp.social.repository.BlockRepository;
import com.hyrrapp.social.repository.FollowRepository;
import com.hyrrapp.social.repository.SocialOutboxEventRepository;
import com.hyrrapp.social.security.SocialJwtTokenProvider;
import com.hyrrapp.social.security.UserPrincipal;
import com.hyrrapp.social.service.FollowService;
import com.hyrrapp.social.service.NetworkDiscoveryService;
import com.hyrrapp.social.service.RelationshipIntegrityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SocialServiceApplication.class)
@ActiveProfiles("test")
public class Module34SocialServiceExtractionTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private FollowService followService;

    @Autowired
    private RelationshipIntegrityService integrityService;

    @Autowired
    private NetworkDiscoveryService discoveryService;

    @Autowired
    private FollowRepository followRepository;

    @Autowired
    private BlockRepository blockRepository;

    @Autowired
    private SocialOutboxEventRepository outboxEventRepository;

    @Autowired
    private SocialJwtTokenProvider tokenProvider;

    @Autowired
    private Environment environment;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        followRepository.deleteAll();
        blockRepository.deleteAll();
        outboxEventRepository.deleteAll();
    }

    @Nested
    @DisplayName("1. Database & Port 5432 Safety Verification")
    class DatabaseSafetyTests {

        @Test
        @DisplayName("Zero port 5432 safety: verify test datasource does NOT connect to port 5432")
        void verifyZeroPort5432Safety() {
            String datasourceUrl = environment.getProperty("spring.datasource.url");
            assertThat(datasourceUrl)
                    .isNotNull()
                    .doesNotContain("5432")
                    .contains("jdbc:h2:mem:");
        }
    }

    @Nested
    @DisplayName("2. Follow & Unfollow Lifecycle Tests")
    class FollowLifecycleTests {

        @Test
        @DisplayName("Follow, unfollow, and reciprocal status calculation")
        void testFollowUnfollowReciprocal() {
            ProfileIdentity userA = ProfileIdentity.user(101L);
            ProfileIdentity userB = ProfileIdentity.user(102L);

            // Initial status: not following
            FollowStatusResponse status1 = followService.getFollowStatus(userA, userB);
            assertThat(status1.isFollowing()).isFalse();
            assertThat(status1.getFollowerCount()).isEqualTo(0);

            // User A follows User B
            FollowStatusResponse followRes = followService.follow(userA, userB);
            assertThat(followRes.isFollowing()).isTrue();
            assertThat(followRes.getFollowerCount()).isEqualTo(1);
            assertThat(followRes.getFollowingCount()).isEqualTo(1);

            // User B checks follow status against User A (User B is NOT following User A yet)
            FollowStatusResponse bStatusAgainstA = followService.getFollowStatus(userB, userA);
            assertThat(bStatusAgainstA.isFollowing()).isFalse();
            assertThat(bStatusAgainstA.getFollowerCount()).isEqualTo(0); // Nobody follows User A yet

            // User B follows back (reciprocal)
            followService.follow(userB, userA);
            FollowStatusResponse bFollowsA = followService.getFollowStatus(userB, userA);
            assertThat(bFollowsA.isFollowing()).isTrue();
            assertThat(bFollowsA.getFollowerCount()).isEqualTo(1); // Now User A has 1 follower (User B)

            // Toggle follow: User A unfollows User B via toggle
            FollowStatusResponse toggleRes = followService.toggleFollow(userA, userB);
            assertThat(toggleRes.isFollowing()).isFalse();

            // Re-toggle: User A re-follows User B
            FollowStatusResponse toggleRes2 = followService.toggleFollow(userA, userB);
            assertThat(toggleRes2.isFollowing()).isTrue();

            // Explicit unfollow
            FollowStatusResponse unfollowRes = followService.unfollow(userA, userB);
            assertThat(unfollowRes.isFollowing()).isFalse();
        }

        @Test
        @DisplayName("Self-following is strictly prohibited")
        void testSelfFollowingProhibited() {
            ProfileIdentity userA = ProfileIdentity.user(201L);
            assertThatThrownBy(() -> followService.follow(userA, userA))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cannot follow itself");
        }

        @Test
        @DisplayName("Company profile following: User follows Company and Company follows User")
        void testCompanyProfileFollowing() {
            ProfileIdentity user = ProfileIdentity.user(301L);
            ProfileIdentity company = ProfileIdentity.company(501L);

            // User follows Company
            FollowStatusResponse userFollowsComp = followService.follow(user, company);
            assertThat(userFollowsComp.isFollowing()).isTrue();
            assertThat(userFollowsComp.getTargetType()).isEqualTo(TargetType.COMPANY);
            assertThat(userFollowsComp.getTargetId()).isEqualTo(501L);

            // Follow counts verification
            FollowCountsResponse compCounts = followService.getCounts(company);
            assertThat(compCounts.getFollowerCount()).isEqualTo(1);
            assertThat(compCounts.getFollowingCount()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("3. Relationship Integrity & Blocking Tests")
    class RelationshipIntegrityTests {

        @Test
        @DisplayName("Blocking severs mutual follow relationships in both directions and prevents re-following")
        void testBlockingIntegrity() {
            ProfileIdentity user1 = ProfileIdentity.user(401L);
            ProfileIdentity user2 = ProfileIdentity.user(402L);

            // Establish mutual following
            followService.follow(user1, user2);
            followService.follow(user2, user1);
            assertThat(followService.isFollowing(user1, user2)).isTrue();
            assertThat(followService.isFollowing(user2, user1)).isTrue();

            // User 1 blocks User 2
            UserPrincipal blocker = UserPrincipal.of(401L, "user1@example.com", "CANDIDATE", null);
            BlockRequest blockRequest = BlockRequest.builder()
                    .targetId(402L)
                    .targetType(ProfileType.USER)
                    .reason("Harassment")
                    .build();

            BlockedProfileResponse blockRes = integrityService.block(blocker, blockRequest);
            assertThat(blockRes).isNotNull();
            assertThat(blockRes.getBlockedId()).isEqualTo(402L);

            // Both follow relationships must be deleted
            assertThat(followService.isFollowing(user1, user2)).isFalse();
            assertThat(followService.isFollowing(user2, user1)).isFalse();

            // Bidirectional block check
            assertThat(integrityService.isBlocked(ProfileType.USER, 401L, ProfileType.USER, 402L)).isTrue();
            assertThat(integrityService.isBlocked(ProfileType.USER, 402L, ProfileType.USER, 401L)).isTrue();

            // Attempting to follow while blocked must fail
            assertThatThrownBy(() -> followService.follow(user2, user1))
                    .isInstanceOf(org.springframework.security.access.AccessDeniedException.class)
                    .hasMessageContaining("block exists");

            // Unblock
            integrityService.unblock(blocker, 402L, ProfileType.USER);
            assertThat(integrityService.isBlocked(ProfileType.USER, 401L, ProfileType.USER, 402L)).isFalse();
        }

        @Test
        @DisplayName("Self-blocking is prohibited")
        void testSelfBlockingProhibited() {
            UserPrincipal blocker = UserPrincipal.of(501L, "user501@example.com", "CANDIDATE", null);
            BlockRequest request = BlockRequest.builder()
                    .targetId(501L)
                    .targetType(ProfileType.USER)
                    .build();

            assertThatThrownBy(() -> integrityService.block(blocker, request))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cannot block themselves");
        }
    }

    @Nested
    @DisplayName("4. Network Discovery & Recommendations Tests")
    class NetworkDiscoveryTests {

        @Test
        @DisplayName("Network recommendation recommends unfollowed and unblocked members")
        void testNetworkRecommendations() {
            UserPrincipal viewer = UserPrincipal.of(601L, "viewer@example.com", "CANDIDATE", null);

            // Seed graph: User 701 has 3 followers, User 702 has 1 follower
            followService.follow(ProfileIdentity.user(801L), ProfileIdentity.user(701L));
            followService.follow(ProfileIdentity.user(802L), ProfileIdentity.user(701L));
            followService.follow(ProfileIdentity.user(803L), ProfileIdentity.user(701L));

            followService.follow(ProfileIdentity.user(801L), ProfileIdentity.user(702L));

            // Discovery query
            var people = discoveryService.recommendPeople(viewer, null, null, null, PageRequest.of(0, 10));
            assertThat(people.getContent()).isNotEmpty();
            // User 701 with 3 followers should rank first
            assertThat(people.getContent().get(0).getId()).isEqualTo(701L);
            assertThat(people.getContent().get(0).getFollowerCount()).isEqualTo(3L);
        }
    }

    @Nested
    @DisplayName("5. Transactional Outbox Event Publishing Tests")
    class OutboxEventTests {

        @Test
        @DisplayName("Follow and block actions generate transactional outbox events")
        void testOutboxEventGeneration() {
            ProfileIdentity follower = ProfileIdentity.user(901L);
            ProfileIdentity target = ProfileIdentity.user(902L);

            followService.follow(follower, target);

            List<SocialOutboxEvent> events = outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();
            assertThat(events).isNotEmpty();
            assertThat(events.stream().anyMatch(e -> "SOCIAL_FOLLOW_CREATED".equals(e.getEventType()))).isTrue();

            // Block action
            UserPrincipal blocker = UserPrincipal.of(901L, "blocker@example.com", "CANDIDATE", null);
            integrityService.block(blocker, BlockRequest.builder().targetId(902L).targetType(ProfileType.USER).build());

            List<SocialOutboxEvent> updatedEvents = outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();
            assertThat(updatedEvents.stream().anyMatch(e -> "SOCIAL_BLOCK_CREATED".equals(e.getEventType()))).isTrue();
        }
    }

    @Nested
    @DisplayName("6. REST Controllers & Internal Endpoints Integration Tests")
    class ControllerIntegrationTests {

        @Test
        @DisplayName("GET /api/v1/network/profiles/{targetType}/{targetId}/counts endpoint")
        void testPublicCountsEndpoint() throws Exception {
            followService.follow(ProfileIdentity.user(1001L), ProfileIdentity.user(1002L));

            mockMvc.perform(get("/api/v1/network/profiles/USER/1002/counts")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.followerCount").value(1))
                    .andExpect(jsonPath("$.data.followingCount").value(0));
        }

        @Test
        @DisplayName("POST /api/v1/network/follows/{targetType}/{targetId} with valid JWT")
        void testAuthenticatedFollowEndpoint() throws Exception {
            String token = tokenProvider.generateToken(2001L, "user2001@example.com", "CANDIDATE", null);

            mockMvc.perform(post("/api/v1/network/follows/USER/2002")
                            .header("Authorization", "Bearer " + token)
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.following").value(true));
        }

        @Test
        @DisplayName("Internal S2S endpoints with valid X-Internal-Service-Key")
        void testInternalServiceEndpoints() throws Exception {
            followService.follow(ProfileIdentity.user(3001L), ProfileIdentity.user(3002L));

            mockMvc.perform(get("/internal/v1/social/is-following")
                            .header("X-Internal-Service-Key", "test-internal-service-secret-key-min-32-chars")
                            .header("X-Caller-Service", "messaging")
                            .param("followerType", "USER")
                            .param("followerId", "3001")
                            .param("targetType", "USER")
                            .param("targetId", "3002")
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data").value(true));
        }
    }
}

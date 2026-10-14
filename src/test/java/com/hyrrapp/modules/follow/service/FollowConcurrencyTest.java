package com.hyrrapp.modules.follow.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class FollowConcurrencyTest {

    @Autowired
    private FollowService followService;

    @Autowired
    private FollowRepository followRepository;

    @Autowired
    private UserRepository userRepository;

    private User followerUser;
    private User targetUser;

    @BeforeEach
    void setUp() {
        followRepository.deleteAll();

        // Create or find test users
        followerUser = userRepository.findByEmail("concurrent.follower@example.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .email("concurrent.follower@example.com")
                        .firstName("Concurrent")
                        .lastName("Follower")
                        .password("Password123!")
                        .role(Role.USER)
                        .active(true)
                        .deleted(false)
                        .build()));

        targetUser = userRepository.findByEmail("concurrent.target@example.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .email("concurrent.target@example.com")
                        .firstName("Concurrent")
                        .lastName("Target")
                        .password("Password123!")
                        .role(Role.USER)
                        .active(true)
                        .deleted(false)
                        .build()));
    }

    @Test
    @DisplayName("Concurrent follow requests from multiple threads create exactly one relationship and return successfully")
    void testConcurrentFollowRequests_NoDuplicates() throws InterruptedException, ExecutionException {
        int threadCount = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        List<Future<FollowStatusResponse>> futures = new ArrayList<>();

        ProfileIdentity follower = ProfileIdentity.user(followerUser.getId());
        ProfileIdentity target = ProfileIdentity.user(targetUser.getId());

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                // Wait for all threads to be ready for maximum concurrency
                startLatch.await();
                return followService.follow(follower, target);
            }));
        }

        // Release all threads simultaneously
        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        // Collect all results - none should throw unhandled exception
        for (Future<FollowStatusResponse> future : futures) {
            FollowStatusResponse response = future.get();
            assertThat(response).isNotNull();
            assertThat(response.isFollowing()).isTrue();
        }

        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        // Authoritative database check: exactly ONE active relationship exists
        List<Follow> persistedFollows = followRepository.findByFollowerTypeAndFollowerIdAndTargetType(
                follower.getType(), follower.getId(), TargetType.USER);

        assertThat(persistedFollows).hasSize(1);
        assertThat(persistedFollows.get(0).getTargetId()).isEqualTo(targetUser.getId());

        // Count queries
        assertThat(followRepository.countByTargetTypeAndTargetId(TargetType.USER, targetUser.getId())).isEqualTo(1L);
        assertThat(followRepository.countByFollowerTypeAndFollowerId(follower.getType(), followerUser.getId())).isEqualTo(1L);
    }

    @Test
    @DisplayName("Concurrent unfollow requests from multiple threads remove relationship cleanly without errors")
    void testConcurrentUnfollowRequests_Idempotent() throws InterruptedException, ExecutionException {
        // Pre-create follow relationship
        ProfileIdentity follower = ProfileIdentity.user(followerUser.getId());
        ProfileIdentity target = ProfileIdentity.user(targetUser.getId());
        followService.follow(follower, target);

        int threadCount = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        List<Future<FollowStatusResponse>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await();
                return followService.unfollow(follower, target);
            }));
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        for (Future<FollowStatusResponse> future : futures) {
            FollowStatusResponse response = future.get();
            assertThat(response).isNotNull();
            assertThat(response.isFollowing()).isFalse();
        }

        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        // Database must have 0 relationships
        assertThat(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                follower.getType(), follower.getId(), TargetType.USER, targetUser.getId())).isFalse();
    }
}

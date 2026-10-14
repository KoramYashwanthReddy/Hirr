package com.hyrrapp.modules.follow.repository;

import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FollowRepositoryTest {

    @Autowired
    private FollowRepository followRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        followRepository.deleteAll();
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("Persist and find directional personal follow relationship (USER -> USER)")
    void testPersistAndFind_UserFollowsUser() {
        Follow follow = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(10L)
                .targetType(TargetType.USER)
                .targetId(20L)
                .createdAt(LocalDateTime.now())
                .build();

        Follow saved = followRepository.save(follow);
        entityManager.flush();

        assertThat(saved.getId()).isNotNull();

        // Directional check: 10 follows 20, but 20 does NOT follow 10
        boolean isFollowing = followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 10L, TargetType.USER, 20L);
        boolean isReverseFollowing = followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 20L, TargetType.USER, 10L);

        assertThat(isFollowing).isTrue();
        assertThat(isReverseFollowing).isFalse();

        // Counts
        assertThat(followRepository.countByTargetTypeAndTargetId(TargetType.USER, 20L)).isEqualTo(1L);
        assertThat(followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, 10L)).isEqualTo(1L);
    }

    @Test
    @DisplayName("Persist and query personal follow of company profile (USER -> COMPANY)")
    void testPersistAndFind_UserFollowsCompany() {
        Follow follow = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(15L)
                .targetType(TargetType.COMPANY)
                .targetId(101L)
                .createdAt(LocalDateTime.now())
                .build();

        followRepository.save(follow);
        entityManager.flush();

        List<Follow> userCompanyFollows = followRepository.findByFollowerTypeAndFollowerIdAndTargetType(
                ProfileType.USER, 15L, TargetType.COMPANY);

        assertThat(userCompanyFollows).hasSize(1);
        assertThat(userCompanyFollows.get(0).getTargetId()).isEqualTo(101L);
        assertThat(followRepository.countByTargetTypeAndTargetId(TargetType.COMPANY, 101L)).isEqualTo(1L);
    }

    @Test
    @DisplayName("Raw ID collision (USER:42 vs COMPANY:42) produces distinct independent relationship records")
    void testRawIdCollision_DistinctRecords() {
        // User 42 follows target 99
        Follow userFollow = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(42L)
                .targetType(TargetType.USER)
                .targetId(99L)
                .build();

        // Company 42 follows target 99
        Follow companyFollow = Follow.builder()
                .followerType(ProfileType.COMPANY)
                .followerId(42L)
                .targetType(TargetType.USER)
                .targetId(99L)
                .build();

        followRepository.save(userFollow);
        followRepository.save(companyFollow);
        entityManager.flush();

        // Count for USER:42 should be 1
        long userFollowingCount = followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, 42L);
        // Count for COMPANY:42 should be 1
        long companyFollowingCount = followRepository.countByFollowerTypeAndFollowerId(ProfileType.COMPANY, 42L);

        assertThat(userFollowingCount).isEqualTo(1L);
        assertThat(companyFollowingCount).isEqualTo(1L);

        // Target 99 has 2 followers
        assertThat(followRepository.countByTargetTypeAndTargetId(TargetType.USER, 99L)).isEqualTo(2L);
    }

    @Test
    @DisplayName("Database unique constraint (uk_follower_target) rejects duplicate active relationships")
    void testUniqueConstraint_RejectsDuplicates() {
        Follow follow1 = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(100L)
                .targetType(TargetType.USER)
                .targetId(200L)
                .build();

        followRepository.save(follow1);
        entityManager.flush();

        Follow duplicateFollow = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(100L)
                .targetType(TargetType.USER)
                .targetId(200L)
                .build();

        assertThatThrownBy(() -> {
            followRepository.save(duplicateFollow);
            entityManager.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Self-following is rejected at entity lifecycle validation")
    void testSelfFollow_EntityValidationRejection() {
        Follow selfFollow = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(77L)
                .targetType(TargetType.USER)
                .targetId(77L)
                .build();

        assertThatThrownBy(() -> {
            followRepository.save(selfFollow);
            entityManager.flush();
        }).hasRootCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Identical numeric ID across different identity types (USER:77 -> COMPANY:77) is permitted")
    void testCrossTypeIdenticalId_Permitted() {
        Follow validCrossFollow = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(77L)
                .targetType(TargetType.COMPANY)
                .targetId(77L)
                .build();

        Follow saved = followRepository.save(validCrossFollow);
        entityManager.flush();

        assertThat(saved.getId()).isNotNull();
        assertThat(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 77L, TargetType.COMPANY, 77L)).isTrue();
    }

    @Test
    @DisplayName("Paginated querying of followers supports offset slices and ordering")
    void testPagination_Followers() {
        // 5 users follow Company 500
        for (long i = 1; i <= 5; i++) {
            followRepository.save(Follow.builder()
                    .followerType(ProfileType.USER)
                    .followerId(i)
                    .targetType(TargetType.COMPANY)
                    .targetId(500L)
                    .createdAt(LocalDateTime.now().minusHours(5 - i))
                    .build());
        }
        entityManager.flush();

        // Request page 0, size 2, sorted by id ASC
        Page<Follow> page0 = followRepository.findByTargetTypeAndTargetId(
                TargetType.COMPANY, 500L, PageRequest.of(0, 2, Sort.by("id").ascending()));

        assertThat(page0.getContent()).hasSize(2);
        assertThat(page0.getTotalElements()).isEqualTo(5);
        assertThat(page0.getTotalPages()).isEqualTo(3);
        assertThat(page0.getContent().get(0).getFollowerId()).isEqualTo(1L);
        assertThat(page0.getContent().get(1).getFollowerId()).isEqualTo(2L);

        // Request page 1, size 2
        Page<Follow> page1 = followRepository.findByTargetTypeAndTargetId(
                TargetType.COMPANY, 500L, PageRequest.of(1, 2, Sort.by("id").ascending()));

        assertThat(page1.getContent()).hasSize(2);
        assertThat(page1.getContent().get(0).getFollowerId()).isEqualTo(3L);
        assertThat(page1.getContent().get(1).getFollowerId()).isEqualTo(4L);
    }

    @Test
    @DisplayName("Delete relationship cleanly removes active follow record")
    void testDeleteRelationship() {
        Follow follow = Follow.builder()
                .followerType(ProfileType.USER)
                .followerId(88L)
                .targetType(TargetType.USER)
                .targetId(99L)
                .build();

        followRepository.save(follow);
        entityManager.flush();

        assertThat(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 88L, TargetType.USER, 99L)).isTrue();

        followRepository.deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 88L, TargetType.USER, 99L);
        entityManager.flush();

        assertThat(followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                ProfileType.USER, 88L, TargetType.USER, 99L)).isFalse();
    }

    @Test
    @DisplayName("Legacy query methods remain functional with backwards compatibility")
    void testLegacyQueryCompatibility() {
        Follow follow = Follow.builder()
                .followerId(12L) // Defaults followerType to USER
                .targetType(TargetType.USER)
                .targetId(34L)
                .build();

        followRepository.save(follow);
        entityManager.flush();

        assertThat(followRepository.existsByFollowerIdAndTargetTypeAndTargetId(12L, TargetType.USER, 34L)).isTrue();
        assertThat(followRepository.countByFollowerId(12L)).isEqualTo(1L);
        assertThat(followRepository.countByTargetTypeAndTargetId(TargetType.USER, 34L)).isEqualTo(1L);

        Optional<Follow> found = followRepository.findByFollowerIdAndTargetTypeAndTargetId(12L, TargetType.USER, 34L);
        assertThat(found).isPresent();
        assertThat(found.get().getFollowerType()).isEqualTo(ProfileType.USER);
    }
}

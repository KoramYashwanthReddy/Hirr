package com.hyrrapp.social.repository;

import com.hyrrapp.social.domain.ProfileType;
import com.hyrrapp.social.entity.Follow;
import com.hyrrapp.social.entity.TargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FollowRepository extends JpaRepository<Follow, Long> {

    interface TargetFollowerCount {
        Long getTargetId();
        Long getFollowerCount();
    }

    @Query(value = "SELECT target_id AS \"targetId\", COUNT(*) AS \"followerCount\" FROM follows " +
            "WHERE target_type = :targetType AND target_id NOT IN (:excludedIds) " +
            "AND (:query IS NULL OR LOWER(CONCAT(:labelPrefix, CAST(target_id AS TEXT))) LIKE CONCAT('%', LOWER(:query), '%')) " +
            "GROUP BY target_id ORDER BY LEAST(COUNT(*) * 5, CASE WHEN :targetType = 'USER' THEN 50 ELSE 40 END) DESC, target_id ASC",
            countQuery = "SELECT COUNT(DISTINCT target_id) FROM follows " +
                    "WHERE target_type = :targetType AND target_id NOT IN (:excludedIds) " +
                    "AND (:query IS NULL OR LOWER(CONCAT(:labelPrefix, CAST(target_id AS TEXT))) LIKE CONCAT('%', LOWER(:query), '%'))",
            nativeQuery = true)
    Page<TargetFollowerCount> findRankedTargetFollowerCounts(
            @org.springframework.data.repository.query.Param("targetType") String targetType,
            @org.springframework.data.repository.query.Param("excludedIds") java.util.Collection<Long> excludedIds,
            @org.springframework.data.repository.query.Param("labelPrefix") String labelPrefix,
            @org.springframework.data.repository.query.Param("query") String query,
            Pageable pageable);

    // ========================================================
    // Canonical Type-Aware Queries
    // ========================================================

    boolean existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
            ProfileType followerType, Long followerId, TargetType targetType, Long targetId);

    Optional<Follow> findByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
            ProfileType followerType, Long followerId, TargetType targetType, Long targetId);

    @Modifying
    @Query("DELETE FROM Follow f WHERE f.followerType = :followerType AND f.followerId = :followerId AND f.targetType = :targetType AND f.targetId = :targetId")
    void deleteByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
            @Param("followerType") ProfileType followerType,
            @Param("followerId") Long followerId,
            @Param("targetType") TargetType targetType,
            @Param("targetId") Long targetId);

    long countByFollowerTypeAndFollowerId(ProfileType followerType, Long followerId);

    long countByFollowerTypeAndFollowerIdAndTargetType(ProfileType followerType, Long followerId, TargetType targetType);

    List<Follow> findByFollowerTypeAndFollowerId(ProfileType followerType, Long followerId);

    List<Follow> findByFollowerTypeAndFollowerIdAndTargetType(ProfileType followerType, Long followerId, TargetType targetType);

    // ========================================================
    // Paginated Projections for Large-Scale Queries
    // ========================================================

    Page<Follow> findByTargetTypeAndTargetId(TargetType targetType, Long targetId, Pageable pageable);

    Page<Follow> findByFollowerTypeAndFollowerId(ProfileType followerType, Long followerId, Pageable pageable);

    Page<Follow> findByFollowerTypeAndFollowerIdAndTargetType(
            ProfileType followerType, Long followerId, TargetType targetType, Pageable pageable);

    Page<Follow> findByFollowerId(Long followerId, Pageable pageable);

    Page<Follow> findByFollowerIdAndTargetType(Long followerId, TargetType targetType, Pageable pageable);

    // ========================================================
    // Legacy / Backward-Compatible Queries
    // ========================================================

    boolean existsByFollowerIdAndTargetTypeAndTargetId(Long followerId, TargetType targetType, Long targetId);

    Optional<Follow> findByFollowerIdAndTargetTypeAndTargetId(Long followerId, TargetType targetType, Long targetId);

    long countByTargetTypeAndTargetId(TargetType targetType, Long targetId);

    long countByFollowerId(Long followerId);

    long countByFollowerIdAndTargetType(Long followerId, TargetType targetType);

    List<Follow> findByTargetTypeAndTargetId(TargetType targetType, Long targetId);

    List<Follow> findByFollowerId(Long followerId);

    List<Follow> findByFollowerIdAndTargetType(Long followerId, TargetType targetType);

    void deleteByFollowerIdAndTargetTypeAndTargetId(Long followerId, TargetType targetType, Long targetId);
}

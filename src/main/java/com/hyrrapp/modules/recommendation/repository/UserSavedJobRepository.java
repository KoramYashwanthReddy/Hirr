package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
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
public interface UserSavedJobRepository extends JpaRepository<UserSavedJob, Long> {

    Optional<UserSavedJob> findByUserIdAndJobId(Long userId, Long jobId);

    Page<UserSavedJob> findByUserId(Long userId, Pageable pageable);

    List<UserSavedJob> findByUserId(Long userId);

    boolean existsByUserIdAndJobId(Long userId, Long jobId);

    @Modifying
    @Query("DELETE FROM UserSavedJob s WHERE s.userId = :userId AND s.jobId = :jobId")
    void deleteByUserIdAndJobId(@Param("userId") Long userId, @Param("jobId") Long jobId);

    long countByUserId(Long userId);

    long countByJobId(Long jobId);

    @Query("SELECT s.jobId FROM UserSavedJob s WHERE s.userId = :userId")
    List<Long> findJobIdsByUserId(@Param("userId") Long userId);

    long countByCreatedAtBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);

    long countByJobIdAndCreatedAtBetween(Long jobId, java.time.LocalDateTime start, java.time.LocalDateTime end);
}

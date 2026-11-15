package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.JobStar;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for GitHub-style Job Stars.
 */
@Repository
public interface JobStarRepository extends JpaRepository<JobStar, Long> {

    Optional<JobStar> findByUserIdAndJobId(Long userId, Long jobId);

    @Modifying
    @Query(value = "INSERT INTO job_stars (user_id, job_id, created_at) " +
            "SELECT :userId, :jobId, CURRENT_TIMESTAMP " +
            "WHERE NOT EXISTS (SELECT 1 FROM job_stars WHERE user_id = :userId AND job_id = :jobId)", nativeQuery = true)
    int insertIfAbsent(@Param("userId") Long userId, @Param("jobId") Long jobId);

    boolean existsByUserIdAndJobId(Long userId, Long jobId);

    Page<JobStar> findByUserId(Long userId, Pageable pageable);

    List<JobStar> findByUserId(Long userId);

    long countByJobId(Long jobId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM JobStar s WHERE s.userId = :userId AND s.jobId = :jobId")
    int deleteByUserIdAndJobId(@Param("userId") Long userId, @Param("jobId") Long jobId);

    @Query("SELECT s.jobId FROM JobStar s WHERE s.userId = :userId")
    List<Long> findJobIdsByUserId(@Param("userId") Long userId);
}

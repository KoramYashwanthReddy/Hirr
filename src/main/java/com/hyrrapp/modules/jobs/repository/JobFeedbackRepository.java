package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.JobFeedback;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface JobFeedbackRepository extends JpaRepository<JobFeedback, Long> {

    List<JobFeedback> findByJobIdOrderByCreatedAtDesc(Long jobId);

    List<JobFeedback> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<JobFeedback> findByUserIdAndJobId(Long userId, Long jobId);

    long countByUserIdAndCreatedAtAfter(Long userId, LocalDateTime after);

    Page<JobFeedback> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
}

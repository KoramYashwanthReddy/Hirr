package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.RecruiterTask;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecruiterTaskRepository extends JpaRepository<RecruiterTask, Long> {

    List<RecruiterTask> findByCompanyIdAndRecruiterIdOrderByCreatedAtDesc(Long companyId, Long recruiterId);

    Page<RecruiterTask> findByCompanyIdAndStatusOrderByCreatedAtDesc(Long companyId, String status, Pageable pageable);

    List<RecruiterTask> findByJobId(Long jobId);
}

package com.hyrrapp.modules.support.job.repository;

import com.hyrrapp.modules.support.job.entity.JobDeadLetterEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository("supportJobDeadLetterRepository")
public interface JobDeadLetterRepository extends JpaRepository<JobDeadLetterEntity, String> {
    Optional<JobDeadLetterEntity> findByJobId(String jobId);
    Page<JobDeadLetterEntity> findAllByOrderByQuarantinedAtDesc(Pageable pageable);
    long count();
}


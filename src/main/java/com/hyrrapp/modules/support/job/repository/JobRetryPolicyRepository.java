package com.hyrrapp.modules.support.job.repository;

import com.hyrrapp.modules.support.job.entity.JobRetryPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository("supportJobRetryPolicyRepository")
public interface JobRetryPolicyRepository extends JpaRepository<JobRetryPolicyEntity, String> {
    Optional<JobRetryPolicyEntity> findByName(String name);
}


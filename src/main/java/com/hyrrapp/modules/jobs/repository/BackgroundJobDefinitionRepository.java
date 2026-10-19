package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.BackgroundJobDefinitionEntity;
import com.hyrrapp.modules.jobs.enums.JobType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BackgroundJobDefinitionRepository extends JpaRepository<BackgroundJobDefinitionEntity, Long> {

    Optional<BackgroundJobDefinitionEntity> findByJobType(JobType jobType);

    boolean existsByJobType(JobType jobType);
}

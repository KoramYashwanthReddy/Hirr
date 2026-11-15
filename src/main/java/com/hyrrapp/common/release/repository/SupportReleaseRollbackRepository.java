package com.hyrrapp.common.release.repository;

import com.hyrrapp.common.release.entity.SupportReleaseRollbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportReleaseRollbackRepository extends JpaRepository<SupportReleaseRollbackEntity, Long> {

    Optional<SupportReleaseRollbackEntity> findByRollbackId(String rollbackId);

    List<SupportReleaseRollbackEntity> findBySourceReleaseIdOrderByExecutedAtDesc(String sourceReleaseId);

    List<SupportReleaseRollbackEntity> findByTargetEnvironment(String targetEnvironment);

    List<SupportReleaseRollbackEntity> findAllByOrderByExecutedAtDesc();

    long countByExecutionStatus(String executionStatus);
}


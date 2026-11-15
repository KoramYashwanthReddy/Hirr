package com.hyrrapp.common.release.repository;

import com.hyrrapp.common.release.entity.SupportReleaseDeploymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportReleaseDeploymentRepository extends JpaRepository<SupportReleaseDeploymentEntity, Long> {

    Optional<SupportReleaseDeploymentEntity> findByDeploymentId(String deploymentId);

    List<SupportReleaseDeploymentEntity> findByReleaseIdOrderByStartedAtDesc(String releaseId);

    List<SupportReleaseDeploymentEntity> findByTargetEnvironment(String targetEnvironment);

    List<SupportReleaseDeploymentEntity> findAllByOrderByStartedAtDesc();

    long countByStatus(String status);
}


package com.hyrrapp.common.delivery.repository;

import com.hyrrapp.common.delivery.entity.SupportDeploymentExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDeploymentExecutionRepository extends JpaRepository<SupportDeploymentExecutionEntity, Long> {
    Optional<SupportDeploymentExecutionEntity> findByDeploymentId(String deploymentId);
    List<SupportDeploymentExecutionEntity> findTop50ByOrderByCreatedAtDesc();
    List<SupportDeploymentExecutionEntity> findByTargetEnvironmentOrderByCreatedAtDesc(String targetEnvironment);
    List<SupportDeploymentExecutionEntity> findByStatusOrderByCreatedAtDesc(String status);
    boolean existsByDeploymentId(String deploymentId);
    boolean existsByTargetEnvironmentAndStatusIn(String targetEnvironment, Collection<String> statuses);
    Optional<SupportDeploymentExecutionEntity> findFirstByTargetEnvironmentAndStatusOrderByCompletedAtDesc(String targetEnvironment, String status);
}


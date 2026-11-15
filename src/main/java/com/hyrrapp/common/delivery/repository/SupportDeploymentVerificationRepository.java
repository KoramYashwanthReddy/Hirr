package com.hyrrapp.common.delivery.repository;

import com.hyrrapp.common.delivery.entity.SupportDeploymentVerificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDeploymentVerificationRepository extends JpaRepository<SupportDeploymentVerificationEntity, Long> {
    Optional<SupportDeploymentVerificationEntity> findByVerificationId(String verificationId);
    List<SupportDeploymentVerificationEntity> findByDeploymentIdOrderByVerifiedAtDesc(String deploymentId);
    Optional<SupportDeploymentVerificationEntity> findFirstByDeploymentIdOrderByVerifiedAtDesc(String deploymentId);
}


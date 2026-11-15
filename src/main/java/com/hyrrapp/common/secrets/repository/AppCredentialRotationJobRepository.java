package com.hyrrapp.common.secrets.repository;

import com.hyrrapp.common.secrets.entity.AppCredentialRotationJobEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppCredentialRotationJobRepository extends JpaRepository<AppCredentialRotationJobEntity, Long> {
    Optional<AppCredentialRotationJobEntity> findByRotationId(String rotationId);
    List<AppCredentialRotationJobEntity> findBySecretKeyOrderByStartedAtDesc(String secretKey);
    List<AppCredentialRotationJobEntity> findByStatusOrderByStartedAtDesc(String status);
}


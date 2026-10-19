package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.SecretRotationHistoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SecretRotationHistoryRepository extends JpaRepository<SecretRotationHistoryEntity, Long> {

    List<SecretRotationHistoryEntity> findBySecretKeyOrderByCreatedAtDesc(String secretKey);

    Page<SecretRotationHistoryEntity> findBySecretKeyOrderByCreatedAtDesc(String secretKey, Pageable pageable);

    List<SecretRotationHistoryEntity> findTop10ByOrderByCreatedAtDesc();
}

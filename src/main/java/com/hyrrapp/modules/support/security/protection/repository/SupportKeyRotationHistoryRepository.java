package com.hyrrapp.modules.support.security.protection.repository;

import com.hyrrapp.modules.support.security.protection.entity.SupportKeyRotationHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKeyRotationHistoryRepository extends JpaRepository<SupportKeyRotationHistoryEntity, Long> {

    Optional<SupportKeyRotationHistoryEntity> findByRotationId(String rotationId);

    List<SupportKeyRotationHistoryEntity> findByKeyCategory(String keyCategory);

    List<SupportKeyRotationHistoryEntity> findByStatus(String status);

    List<SupportKeyRotationHistoryEntity> findTop20ByOrderByInitiatedAtDesc();
}


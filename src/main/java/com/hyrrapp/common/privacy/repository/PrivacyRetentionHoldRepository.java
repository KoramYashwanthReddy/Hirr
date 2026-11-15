package com.hyrrapp.common.privacy.repository;

import com.hyrrapp.common.privacy.entity.PrivacyRetentionHoldEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PrivacyRetentionHoldRepository extends JpaRepository<PrivacyRetentionHoldEntity, Long> {
    Optional<PrivacyRetentionHoldEntity> findByHoldId(String holdId);
    List<PrivacyRetentionHoldEntity> findByTargetSubjectIdentifier(String targetSubjectIdentifier);
    List<PrivacyRetentionHoldEntity> findByStatus(String status);
    List<PrivacyRetentionHoldEntity> findByCompanyScope(String companyScope);
    List<PrivacyRetentionHoldEntity> findByOrderByCreatedAtDesc();
    boolean existsByTargetSubjectIdentifierAndStatus(String targetSubjectIdentifier, String status);
    boolean existsByHoldId(String holdId);
}


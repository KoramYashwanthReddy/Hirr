package com.hyrrapp.modules.support.privacy.repository;

import com.hyrrapp.modules.support.privacy.entity.SupportPrivacyLegalHoldEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportPrivacyLegalHoldRepository extends JpaRepository<SupportPrivacyLegalHoldEntity, Long> {

    Optional<SupportPrivacyLegalHoldEntity> findByHoldId(String holdId);

    List<SupportPrivacyLegalHoldEntity> findByStatus(String status);

    List<SupportPrivacyLegalHoldEntity> findByCompanyScope(String companyScope);

    List<SupportPrivacyLegalHoldEntity> findByStatusAndCompanyScope(String status, String companyScope);

    List<SupportPrivacyLegalHoldEntity> findByStatusAndTargetIdentifier(String status, String targetIdentifier);
}


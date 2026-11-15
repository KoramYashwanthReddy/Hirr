package com.hyrrapp.modules.support.privacy.repository;

import com.hyrrapp.modules.support.privacy.entity.SupportPrivacyRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportPrivacyRequestRepository extends JpaRepository<SupportPrivacyRequestEntity, Long> {

    Optional<SupportPrivacyRequestEntity> findByRequestId(String requestId);

    List<SupportPrivacyRequestEntity> findByRequesterId(String requesterId);

    List<SupportPrivacyRequestEntity> findByCompanyScope(String companyScope);

    List<SupportPrivacyRequestEntity> findByStatus(String status);

    List<SupportPrivacyRequestEntity> findByCompanyScopeAndStatus(String companyScope, String status);

    List<SupportPrivacyRequestEntity> findBySubjectIdentifier(String subjectIdentifier);
}


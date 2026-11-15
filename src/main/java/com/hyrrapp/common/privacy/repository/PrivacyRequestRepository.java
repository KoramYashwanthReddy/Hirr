package com.hyrrapp.common.privacy.repository;

import com.hyrrapp.common.privacy.entity.PrivacyRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PrivacyRequestRepository extends JpaRepository<PrivacyRequestEntity, Long> {
    Optional<PrivacyRequestEntity> findByRequestId(String requestId);
    List<PrivacyRequestEntity> findBySubjectIdentifier(String subjectIdentifier);
    List<PrivacyRequestEntity> findByStatus(String status);
    List<PrivacyRequestEntity> findByRequestType(String requestType);
    List<PrivacyRequestEntity> findByCompanyScope(String companyScope);
    List<PrivacyRequestEntity> findByOrderByRequestedAtDesc();
    boolean existsByRequestId(String requestId);
}


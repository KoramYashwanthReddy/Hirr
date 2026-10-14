package com.hyrrapp.modules.integration.consent.repository;

import com.hyrrapp.modules.integration.consent.entity.IntegrationConsent;
import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationConsentRepository extends JpaRepository<IntegrationConsent, Long> {

    Optional<IntegrationConsent> findByConsentKey(String consentKey);

    List<IntegrationConsent> findByInstanceIdOrderByCreatedAtDesc(Long instanceId);

    @Query("SELECT c FROM IntegrationConsent c WHERE c.instanceId = :instanceId AND c.status = 'APPROVED' AND (c.expiresAt IS NULL OR c.expiresAt > :now) ORDER BY c.createdAt DESC")
    List<IntegrationConsent> findActiveApprovedByInstanceId(@Param("instanceId") Long instanceId, @Param("now") LocalDateTime now);

    @Query("SELECT c FROM IntegrationConsent c WHERE c.instanceId = :instanceId AND c.status = 'PENDING' ORDER BY c.createdAt DESC")
    List<IntegrationConsent> findPendingByInstanceId(@Param("instanceId") Long instanceId);

    Page<IntegrationConsent> findByScopeAndCompanyId(IntegrationScope scope, Long companyId, Pageable pageable);

    Page<IntegrationConsent> findByScopeAndCompanyIdAndStatus(IntegrationScope scope, Long companyId, ConsentStatus status, Pageable pageable);

    Page<IntegrationConsent> findByScopeAndUserId(IntegrationScope scope, Long userId, Pageable pageable);

    Page<IntegrationConsent> findByScopeAndUserIdAndStatus(IntegrationScope scope, Long userId, ConsentStatus status, Pageable pageable);

    Page<IntegrationConsent> findByScope(IntegrationScope scope, Pageable pageable);

    Page<IntegrationConsent> findByScopeAndStatus(IntegrationScope scope, ConsentStatus status, Pageable pageable);

    List<IntegrationConsent> findByStatusAndExpiresAtBefore(ConsentStatus status, LocalDateTime now);
}

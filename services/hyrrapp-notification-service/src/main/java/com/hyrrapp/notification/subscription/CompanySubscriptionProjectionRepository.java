package com.hyrrapp.notification.subscription;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Module 29: Spring Data JPA Repository for Notification Subscription Projections.
 */
@Repository
public interface CompanySubscriptionProjectionRepository extends JpaRepository<CompanySubscriptionProjection, Long> {

    Optional<CompanySubscriptionProjection> findByCompanyId(Long companyId);

    Optional<CompanySubscriptionProjection> findBySubscriptionId(Long subscriptionId);

    List<CompanySubscriptionProjection> findByLastReconciledAtBeforeOrLastReconciledAtIsNull(
            LocalDateTime cutoff, Pageable pageable);

    List<CompanySubscriptionProjection> findByReconciliationStatus(
            String reconciliationStatus, Pageable pageable);
}


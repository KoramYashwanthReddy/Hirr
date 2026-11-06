package com.hyrrapp.billing.repository;

import com.hyrrapp.billing.entity.CompanySubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CompanySubscriptionRepository extends JpaRepository<CompanySubscription, Long> {

    Optional<CompanySubscription> findTopByCompanyIdAndStatusOrderByCurrentPeriodEndDesc(
            Long companyId, CompanySubscription.Status status);

    Optional<CompanySubscription> findTopByCompanyIdOrderByCurrentPeriodEndDesc(Long companyId);

    Optional<CompanySubscription> findTopByCompanyIdAndStatusInOrderByCurrentPeriodEndDesc(
            Long companyId, Collection<CompanySubscription.Status> statuses);

    List<CompanySubscription> findByCompanyIdOrderByCurrentPeriodEndDesc(Long companyId);

    @Query("SELECT s FROM CompanySubscription s WHERE s.status IN ('ACTIVE', 'CANCEL_SCHEDULED', 'PAST_DUE') AND s.currentPeriodEnd < :now")
    List<CompanySubscription> findDueForExpiration(@Param("now") LocalDateTime now);

    Optional<CompanySubscription> findByProviderSubscriptionId(String providerSubscriptionId);

    Optional<CompanySubscription> findByProviderCheckoutSessionId(String providerCheckoutSessionId);

    List<CompanySubscription> findByCompanyIdAndPlanCodeAndStatus(Long companyId, String planCode, CompanySubscription.Status status);
}

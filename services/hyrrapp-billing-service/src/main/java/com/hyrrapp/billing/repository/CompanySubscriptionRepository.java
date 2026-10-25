package com.hyrrapp.billing.repository;

import com.hyrrapp.billing.entity.CompanySubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanySubscriptionRepository extends JpaRepository<CompanySubscription, Long> {

    Optional<CompanySubscription> findTopByCompanyIdAndStatusOrderByCurrentPeriodEndDesc(
            Long companyId, CompanySubscription.Status status);

    Optional<CompanySubscription> findTopByCompanyIdOrderByCurrentPeriodEndDesc(Long companyId);
}

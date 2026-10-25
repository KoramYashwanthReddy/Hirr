package com.hyrrapp.messaging.repository;

import com.hyrrapp.messaging.entity.InMailQuota;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InMailQuotaRepository extends JpaRepository<InMailQuota, Long> {

    Optional<InMailQuota> findByUserIdAndBillingCycleMonth(Long userId, String billingCycleMonth);

    Optional<InMailQuota> findByCompanyIdAndBillingCycleMonth(Long companyId, String billingCycleMonth);
}

package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.BillingTrialHistoryEntity;
import com.hyrrapp.modules.billing.entity.TrialStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillingTrialHistoryRepository extends JpaRepository<BillingTrialHistoryEntity, Long> {

    Optional<BillingTrialHistoryEntity> findByUserId(Long userId);

    Optional<BillingTrialHistoryEntity> findByCompanyId(Long companyId);

    Optional<BillingTrialHistoryEntity> findBySubscriptionId(Long subscriptionId);

    boolean existsByUserId(Long userId);

    boolean existsByCompanyId(Long companyId);

    List<BillingTrialHistoryEntity> findByStatusAndTrialEndDateBefore(TrialStatus status, LocalDateTime cutoff);

    Page<BillingTrialHistoryEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}

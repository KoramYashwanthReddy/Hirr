package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportSubscriptionReconciliationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportSubscriptionReconciliationRepository extends JpaRepository<SupportSubscriptionReconciliationEntity, Long> {

    Optional<SupportSubscriptionReconciliationEntity> findByReconciliationReference(String reference);

    List<SupportSubscriptionReconciliationEntity> findBySubscriptionIdOrderByStartedAtDesc(Long subscriptionId);

    List<SupportSubscriptionReconciliationEntity> findByCompanyIdOrderByStartedAtDesc(Long companyId);

    @Query("SELECT r FROM SupportSubscriptionReconciliationEntity r WHERE " +
           "(:mode IS NULL OR r.reconciliationMode = :mode) AND " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:subscriptionId IS NULL OR r.subscriptionId = :subscriptionId) AND " +
           "(:companyId IS NULL OR r.companyId = :companyId) AND " +
           "(:query IS NULL OR LOWER(r.reconciliationReference) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(r.summary) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportSubscriptionReconciliationEntity> searchReconciliations(
            @Param("mode") String mode,
            @Param("status") String status,
            @Param("subscriptionId") Long subscriptionId,
            @Param("companyId") Long companyId,
            @Param("query") String query,
            Pageable pageable);

    @Query("SELECT COUNT(r) FROM SupportSubscriptionReconciliationEntity r WHERE r.status = :status")
    long countByStatus(@Param("status") String status);
}

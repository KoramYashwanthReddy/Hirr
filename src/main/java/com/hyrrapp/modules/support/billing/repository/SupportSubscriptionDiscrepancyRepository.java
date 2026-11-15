package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportSubscriptionDiscrepancyEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportSubscriptionDiscrepancyRepository extends JpaRepository<SupportSubscriptionDiscrepancyEntity, Long> {

    Optional<SupportSubscriptionDiscrepancyEntity> findByDiscrepancyReference(String reference);

    List<SupportSubscriptionDiscrepancyEntity> findByReconciliationId(Long reconciliationId);

    List<SupportSubscriptionDiscrepancyEntity> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);

    List<SupportSubscriptionDiscrepancyEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    @Query("SELECT d FROM SupportSubscriptionDiscrepancyEntity d WHERE " +
           "(:category IS NULL OR d.category = :category) AND " +
           "(:status IS NULL OR d.status = :status) AND " +
           "(:severity IS NULL OR d.severity = :severity) AND " +
           "(:subscriptionId IS NULL OR d.subscriptionId = :subscriptionId) AND " +
           "(:query IS NULL OR LOWER(d.discrepancyReference) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(d.expectedState) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(d.observedState) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportSubscriptionDiscrepancyEntity> searchDiscrepancies(
            @Param("category") String category,
            @Param("status") String status,
            @Param("severity") String severity,
            @Param("subscriptionId") Long subscriptionId,
            @Param("query") String query,
            Pageable pageable);

    @Query("SELECT COUNT(d) FROM SupportSubscriptionDiscrepancyEntity d WHERE d.status = :status")
    long countByStatus(@Param("status") String status);
}

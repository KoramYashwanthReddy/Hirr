package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportPlanChangeRequestEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportPlanChangeRequestRepository extends JpaRepository<SupportPlanChangeRequestEntity, Long> {

    Optional<SupportPlanChangeRequestEntity> findByRequestReference(String requestReference);

    List<SupportPlanChangeRequestEntity> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);

    List<SupportPlanChangeRequestEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    long countBySubscriptionIdAndStatusNotIn(Long subscriptionId, Collection<String> statuses);

    @Query("SELECT r FROM SupportPlanChangeRequestEntity r WHERE " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:changeType IS NULL OR r.changeType = :changeType) AND " +
           "(:subscriptionId IS NULL OR r.subscriptionId = :subscriptionId) AND " +
           "(:companyId IS NULL OR r.companyId = :companyId) AND " +
           "(:query IS NULL OR LOWER(r.requestReference) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(r.currentPlanName) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(r.targetPlanName) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportPlanChangeRequestEntity> searchPlanChangeRequests(
            @Param("status") String status,
            @Param("changeType") String changeType,
            @Param("subscriptionId") Long subscriptionId,
            @Param("companyId") Long companyId,
            @Param("query") String query,
            Pageable pageable);

    @Query("SELECT COUNT(r) FROM SupportPlanChangeRequestEntity r WHERE r.status = :status")
    long countByStatus(@Param("status") String status);
}

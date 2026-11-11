package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlanEntity, Long> {
    List<SubscriptionPlanEntity> findByIdGreaterThanOrderByIdAsc(Long id, Pageable pageable);
    @Query("SELECT p FROM SubscriptionPlanEntity p WHERE (:query = '' OR " +
            "LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(p.code) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(COALESCE(p.description, '')) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY p.id ASC")
    List<SubscriptionPlanEntity> searchGlobal(@Param("query") String query, Pageable pageable);
    Optional<SubscriptionPlanEntity> findByCode(String code);
    Optional<SubscriptionPlanEntity> findByCodeIgnoreCase(String code);
    Optional<SubscriptionPlanEntity> findByNameIgnoreCase(String name);
    List<SubscriptionPlanEntity> findByAudience(PlanAudience audience);
    List<SubscriptionPlanEntity> findByStatus(PlanStatus status);
    List<SubscriptionPlanEntity> findByAudienceAndStatus(PlanAudience audience, PlanStatus status);
    long countByStatus(PlanStatus status);
}

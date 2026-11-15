package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.ImprovementPlanEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ImprovementPlanRepository extends JpaRepository<ImprovementPlanEntity, Long> {

    Optional<ImprovementPlanEntity> findByPlanId(String planId);

    @Query("SELECT p FROM ImprovementPlanEntity p WHERE " +
           "(:companyId IS NULL OR p.companyId = :companyId OR p.companyId = 'ALL') AND " +
           "(:status IS NULL OR p.status = :status) AND " +
           "(:planType IS NULL OR p.planType = :planType) AND " +
           "(:targetAgentId IS NULL OR p.targetAgentId = :targetAgentId) " +
           "ORDER BY p.createdAt DESC")
    Page<ImprovementPlanEntity> searchPlans(
            @Param("companyId") String companyId,
            @Param("status") String status,
            @Param("planType") String planType,
            @Param("targetAgentId") Long targetAgentId,
            Pageable pageable);

    @Query("SELECT COUNT(p) FROM ImprovementPlanEntity p WHERE " +
           "(:companyId IS NULL OR p.companyId = :companyId OR p.companyId = 'ALL') AND " +
           "p.status = :status")
    long countByCompanyAndStatus(@Param("companyId") String companyId, @Param("status") String status);

    @Query("SELECT COUNT(p) FROM ImprovementPlanEntity p WHERE " +
           "(:companyId IS NULL OR p.companyId = :companyId OR p.companyId = 'ALL') AND " +
           "p.status = 'ACTIVE'")
    long countActivePlans(@Param("companyId") String companyId);
}


package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.ProcessInitiativeEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProcessInitiativeRepository extends JpaRepository<ProcessInitiativeEntity, Long> {

    Optional<ProcessInitiativeEntity> findByInitiativeId(String initiativeId);

    @Query("SELECT p FROM ProcessInitiativeEntity p WHERE " +
           "(:companyId IS NULL OR p.companyId = :companyId OR p.companyId = 'ALL') AND " +
           "(:status IS NULL OR p.status = :status) " +
           "ORDER BY p.createdAt DESC")
    Page<ProcessInitiativeEntity> searchInitiatives(
            @Param("companyId") String companyId,
            @Param("status") String status,
            Pageable pageable);

    @Query("SELECT COUNT(p) FROM ProcessInitiativeEntity p WHERE " +
           "(:companyId IS NULL OR p.companyId = :companyId OR p.companyId = 'ALL') AND " +
           "p.status = :status")
    long countByCompanyAndStatus(@Param("companyId") String companyId, @Param("status") String status);

    @Query("SELECT COUNT(p) FROM ProcessInitiativeEntity p WHERE p.status = 'UNDER_REVIEW'")
    long countAwaitingApproval();
}


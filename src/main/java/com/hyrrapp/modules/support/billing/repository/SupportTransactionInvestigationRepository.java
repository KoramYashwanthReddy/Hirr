package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportTransactionInvestigationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTransactionInvestigationRepository extends JpaRepository<SupportTransactionInvestigationEntity, Long> {

    Optional<SupportTransactionInvestigationEntity> findByInvestigationReference(String investigationReference);

    List<SupportTransactionInvestigationEntity> findByTransactionId(Long transactionId);

    List<SupportTransactionInvestigationEntity> findByCaseId(Long caseId);

    List<SupportTransactionInvestigationEntity> findByInvestigatorId(String investigatorId);

    @Query("SELECT i FROM SupportTransactionInvestigationEntity i WHERE " +
            "(:status IS NULL OR i.status = :status) AND " +
            "(:category IS NULL OR i.category = :category) AND " +
            "(:discrepancyType IS NULL OR i.discrepancyType = :discrepancyType) AND " +
            "(:query IS NULL OR LOWER(i.investigationReference) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(i.findingsSummary) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportTransactionInvestigationEntity> searchInvestigations(@Param("status") String status,
                                                                     @Param("category") String category,
                                                                     @Param("discrepancyType") String discrepancyType,
                                                                     @Param("query") String query,
                                                                     Pageable pageable);

    long countByStatus(String status);

    long countByDiscrepancyTypeNot(String discrepancyType);
}


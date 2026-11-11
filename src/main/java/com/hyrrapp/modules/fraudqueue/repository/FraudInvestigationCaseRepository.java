package com.hyrrapp.modules.fraudqueue.repository;

import com.hyrrapp.modules.fraudqueue.entity.FraudInvestigationCaseEntity;
import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudInvestigationCaseRepository extends JpaRepository<FraudInvestigationCaseEntity, Long> {

    Optional<FraudInvestigationCaseEntity> findByCaseReference(String caseReference);

    Optional<FraudInvestigationCaseEntity> findByCompanyIdAndCaseReference(Long companyId, String caseReference);

    List<FraudInvestigationCaseEntity> findByCompanyIdAndReferralId(Long companyId, Long referralId);

    Page<FraudInvestigationCaseEntity> findByCompanyId(Long companyId, Pageable pageable);

    @Query("SELECT c FROM FraudInvestigationCaseEntity c WHERE c.companyId = :companyId " +
           "AND (:status IS NULL OR c.status = :status) " +
           "AND (:priority IS NULL OR c.priority = :priority) " +
           "ORDER BY c.createdAt DESC")
    Page<FraudInvestigationCaseEntity> findFiltered(
            @Param("companyId") Long companyId,
            @Param("status") CaseStatus status,
            @Param("priority") CasePriority priority,
            Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, CaseStatus status);

    long countByCompanyIdAndPriority(Long companyId, CasePriority priority);

    long countByStatus(CaseStatus status);

    long countByPriority(CasePriority priority);

    long countByCreatedAtAfter(java.time.LocalDateTime date);

    boolean existsByReferralIdAndStatusNotIn(Long referralId, java.util.Collection<CaseStatus> statuses);

    java.util.Optional<FraudInvestigationCaseEntity> findTopByReferralIdOrderByCreatedAtDesc(Long referralId);

    @Query("SELECT c FROM FraudInvestigationCaseEntity c WHERE " +
           "(:companyId IS NULL OR c.companyId = :companyId) " +
           "AND (:status IS NULL OR c.status = :status) " +
           "AND (:priority IS NULL OR c.priority = :priority) " +
           "AND (:riskCategory IS NULL OR c.riskCategory = :riskCategory) " +
           "AND (CAST(:query AS string) IS NULL " +
           "     OR LOWER(c.caseReference) LIKE CAST(:query AS string) " +
           "     OR LOWER(c.subjectId) LIKE CAST(:query AS string) " +
           "     OR LOWER(c.investigationObjective) LIKE CAST(:query AS string)) " +
           "ORDER BY c.createdAt DESC")
    Page<FraudInvestigationCaseEntity> searchCases(
            @Param("companyId") Long companyId,
            @Param("status") CaseStatus status,
            @Param("priority") CasePriority priority,
            @Param("riskCategory") String riskCategory,
            @Param("query") String query,
            Pageable pageable);
}


package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportCaseVerificationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportCaseVerificationRepository extends JpaRepository<SupportCaseVerificationEntity, Long> {

    Optional<SupportCaseVerificationEntity> findByVerificationReference(String verificationReference);

    List<SupportCaseVerificationEntity> findByBillingCaseIdOrderByCreatedAtDesc(Long billingCaseId);

    Optional<SupportCaseVerificationEntity> findTopByBillingCaseIdOrderByAttemptNumberDesc(Long billingCaseId);

    Optional<SupportCaseVerificationEntity> findTopByBillingCaseIdOrderByCreatedAtDesc(Long billingCaseId);

    @Query("SELECT v FROM SupportCaseVerificationEntity v WHERE " +
           "(:caseCategory IS NULL OR v.caseCategory = :caseCategory) AND " +
           "(:verificationStatus IS NULL OR v.verificationStatus = :verificationStatus) AND " +
           "(:query IS NULL OR LOWER(v.verificationReference) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(v.caseReference) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(v.resolutionSummary) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportCaseVerificationEntity> searchVerifications(
            @Param("caseCategory") String caseCategory,
            @Param("verificationStatus") String verificationStatus,
            @Param("query") String query,
            Pageable pageable);

    @Query("SELECT COUNT(v) FROM SupportCaseVerificationEntity v WHERE v.verificationStatus = :status")
    long countByVerificationStatus(@Param("status") String status);

    @Query("SELECT COUNT(v) FROM SupportCaseVerificationEntity v WHERE v.verificationOutcome = :outcome")
    long countByVerificationOutcome(@Param("outcome") String outcome);
}

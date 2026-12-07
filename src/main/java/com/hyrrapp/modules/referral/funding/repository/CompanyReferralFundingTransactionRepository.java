package com.hyrrapp.modules.referral.funding.repository;

import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingTransactionEntity;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface CompanyReferralFundingTransactionRepository extends JpaRepository<CompanyReferralFundingTransactionEntity, Long>, JpaSpecificationExecutor<CompanyReferralFundingTransactionEntity> {

    Optional<CompanyReferralFundingTransactionEntity> findByTransactionReference(String transactionReference);

    Optional<CompanyReferralFundingTransactionEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<CompanyReferralFundingTransactionEntity> findByGatewayPaymentId(String gatewayPaymentId);

    Optional<CompanyReferralFundingTransactionEntity> findByGatewayOrderId(String gatewayOrderId);

    Page<CompanyReferralFundingTransactionEntity> findByCompanyId(Long companyId, Pageable pageable);

    java.util.List<CompanyReferralFundingTransactionEntity> findByFundingAccountId(Long fundingAccountId);

    java.util.List<CompanyReferralFundingTransactionEntity> findByCompanyId(Long companyId);

    Page<CompanyReferralFundingTransactionEntity> findByCompanyIdAndStatus(Long companyId, FundingTransactionStatus status, Pageable pageable);

    @Query("SELECT t FROM CompanyReferralFundingTransactionEntity t WHERE t.companyId = :companyId " +
           "AND (:status IS NULL OR t.status = :status) " +
           "AND (:currency IS NULL OR t.currency = :currency) " +
           "AND (:startDate IS NULL OR t.createdAt >= :startDate) " +
           "AND (:endDate IS NULL OR t.createdAt <= :endDate)")
    Page<CompanyReferralFundingTransactionEntity> searchTransactions(
            @Param("companyId") Long companyId,
            @Param("status") FundingTransactionStatus status,
            @Param("currency") String currency,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable);
}


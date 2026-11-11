package com.hyrrapp.modules.referral.funding.repository;

import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyReferralFundingAccountRepository extends JpaRepository<CompanyReferralFundingAccountEntity, Long> {

    Optional<CompanyReferralFundingAccountEntity> findByCompanyIdAndCurrency(Long companyId, String currency);

    List<CompanyReferralFundingAccountEntity> findByCompanyId(Long companyId);

    Optional<CompanyReferralFundingAccountEntity> findByAccountNumber(String accountNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM CompanyReferralFundingAccountEntity a WHERE a.id = :id")
    Optional<CompanyReferralFundingAccountEntity> findWithLockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM CompanyReferralFundingAccountEntity a WHERE a.companyId = :companyId AND a.currency = :currency")
    Optional<CompanyReferralFundingAccountEntity> findWithLockByCompanyIdAndCurrency(@Param("companyId") Long companyId, @Param("currency") String currency);

    @Query("SELECT a.currency, COALESCE(SUM(a.totalFundedBalance), 0), COALESCE(SUM(a.availableBalance), 0), COALESCE(SUM(a.reservedBalance), 0) FROM CompanyReferralFundingAccountEntity a WHERE a.status = 'ACTIVE' GROUP BY a.currency")
    List<Object[]> sumFundingBalancesGroupedByCurrency();
}


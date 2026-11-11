package com.hyrrapp.modules.referral.ledger.repository;

import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountEntity;
import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralLedgerAccountRepository extends JpaRepository<ReferralLedgerAccountEntity, Long> {

    @Query("SELECT a FROM ReferralLedgerAccountEntity a WHERE a.accountCode = :code AND " +
            "((:companyId IS NULL AND a.companyId IS NULL) OR a.companyId = :companyId)")
    Optional<ReferralLedgerAccountEntity> findByAccountCodeAndCompany(
            @Param("code") String code,
            @Param("companyId") Long companyId
    );

    @Query("SELECT a FROM ReferralLedgerAccountEntity a WHERE a.accountCode = :code AND " +
            "(a.companyId = :companyId OR a.companyId IS NULL) " +
            "ORDER BY a.companyId DESC NULLS LAST")
    List<ReferralLedgerAccountEntity> findResolvableAccounts(
            @Param("code") String code,
            @Param("companyId") Long companyId
    );

    List<ReferralLedgerAccountEntity> findByCompanyIdOrCompanyIdIsNullOrderByAccountCodeAsc(Long companyId);

    List<ReferralLedgerAccountEntity> findByCompanyIdIsNullOrderByAccountCodeAsc();

    List<ReferralLedgerAccountEntity> findByParentAccountIdOrderByAccountCodeAsc(Long parentAccountId);

    @Query("SELECT a FROM ReferralLedgerAccountEntity a WHERE a.parentAccountId IS NULL AND " +
            "(a.companyId = :companyId OR a.companyId IS NULL) ORDER BY a.accountCode Asc")
    List<ReferralLedgerAccountEntity> findRootAccounts(@Param("companyId") Long companyId);

    List<ReferralLedgerAccountEntity> findByAccountPathStartingWith(String pathPrefix);

    boolean existsByAccountCode(String accountCode);

    Optional<ReferralLedgerAccountEntity> findFirstByAccountCode(String accountCode);

    boolean existsByParentAccountId(Long parentAccountId);

    @Query("SELECT COUNT(a) > 0 FROM ReferralLedgerAccountEntity a WHERE a.accountCode = :code AND " +
            "((:companyId IS NULL AND a.companyId IS NULL) OR a.companyId = :companyId)")
    boolean existsByAccountCodeAndCompany(
            @Param("code") String code,
            @Param("companyId") Long companyId
    );
}


package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.AccountCreditBalanceEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountCreditBalanceRepository extends JpaRepository<AccountCreditBalanceEntity, Long> {

    Optional<AccountCreditBalanceEntity> findByBillingAccountIdAndCurrency(Long billingAccountId, String currency);

    List<AccountCreditBalanceEntity> findByBillingAccountId(Long billingAccountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM AccountCreditBalanceEntity b WHERE b.billingAccountId = :billingAccountId AND b.currency = :currency")
    Optional<AccountCreditBalanceEntity> findByBillingAccountIdAndCurrencyForUpdate(
            @Param("billingAccountId") Long billingAccountId,
            @Param("currency") String currency
    );
}

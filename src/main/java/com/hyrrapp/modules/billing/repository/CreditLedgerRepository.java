package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.CreditLedgerEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CreditLedgerRepository extends JpaRepository<CreditLedgerEntity, Long> {
    List<CreditLedgerEntity> findTop20ByAccountIdAndAudienceOrderByCreatedAtDesc(Long accountId, PlanAudience audience);
}

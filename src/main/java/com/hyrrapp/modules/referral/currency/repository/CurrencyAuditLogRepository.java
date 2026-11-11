package com.hyrrapp.modules.referral.currency.repository;

import com.hyrrapp.modules.referral.currency.entity.CurrencyAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CurrencyAuditLogRepository extends JpaRepository<CurrencyAuditLogEntity, Long> {

    List<CurrencyAuditLogEntity> findAllByCurrencyCodeOrderByCreatedAtDesc(String currencyCode);
}


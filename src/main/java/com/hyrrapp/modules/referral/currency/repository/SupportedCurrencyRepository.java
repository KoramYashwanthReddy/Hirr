package com.hyrrapp.modules.referral.currency.repository;

import com.hyrrapp.modules.referral.currency.entity.SupportedCurrencyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportedCurrencyRepository extends JpaRepository<SupportedCurrencyEntity, String> {

    Optional<SupportedCurrencyEntity> findByCurrencyCodeIgnoreCase(String currencyCode);

    List<SupportedCurrencyEntity> findAllByIsActiveTrue();

    List<SupportedCurrencyEntity> findAllByIsOperationalTrueAndIsActiveTrue();
}


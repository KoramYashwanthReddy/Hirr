package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.TaxProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaxProfileRepository extends JpaRepository<TaxProfileEntity, Long> {

    Optional<TaxProfileEntity> findByBillingAccountId(Long billingAccountId);

    Optional<TaxProfileEntity> findByCompanyId(Long companyId);

    Optional<TaxProfileEntity> findByUserId(Long userId);

    List<TaxProfileEntity> findByCountryCode(String countryCode);
}

package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.TaxJurisdictionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaxJurisdictionRepository extends JpaRepository<TaxJurisdictionEntity, Long> {

    Optional<TaxJurisdictionEntity> findByJurisdictionCode(String jurisdictionCode);

    Optional<TaxJurisdictionEntity> findByCountryCodeAndStateRegionCode(String countryCode, String stateRegionCode);

    List<TaxJurisdictionEntity> findByCountryCode(String countryCode);

    List<TaxJurisdictionEntity> findByStatus(String status);
}

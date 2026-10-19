package com.hyrrapp.modules.billing.tax.service;

import com.hyrrapp.modules.billing.domain.exception.UnsupportedTaxJurisdictionException;
import com.hyrrapp.modules.billing.entity.TaxJurisdictionEntity;
import com.hyrrapp.modules.billing.entity.TaxProfileEntity;
import com.hyrrapp.modules.billing.repository.TaxJurisdictionRepository;
import com.hyrrapp.modules.billing.repository.TaxProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaxJurisdictionResolutionServiceImpl implements TaxJurisdictionResolutionService {

    private final TaxJurisdictionRepository jurisdictionRepository;
    private final TaxProfileRepository profileRepository;

    private static final String SELLER_DEFAULT_JURISDICTION = "IN-TG";
    private static final String INTER_STATE_JURISDICTION = "IN-INTER";
    private static final String GLOBAL_DEFAULT_JURISDICTION = "GLOBAL_DEFAULT";

    @Override
    @Transactional(readOnly = true)
    public TaxJurisdictionEntity resolveJurisdiction(String countryCode, String stateRegionCode, String postalCode) {
        String normalizedCountry = (countryCode != null) ? countryCode.trim().toUpperCase() : "IN";
        String normalizedState = (stateRegionCode != null && !stateRegionCode.isBlank()) 
                ? stateRegionCode.trim().toUpperCase() 
                : null;

        // 1. Direct match on (country, stateRegion)
        if (normalizedState != null) {
            Optional<TaxJurisdictionEntity> directMatch = jurisdictionRepository
                    .findByCountryCodeAndStateRegionCode(normalizedCountry, normalizedState)
                    .filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus()));
            if (directMatch.isPresent()) {
                return directMatch.get();
            }
        }

        // 2. Special rules for India (GST regime: Intra-State Telangana vs Inter-State IGST)
        if ("IN".equalsIgnoreCase(normalizedCountry)) {
            if ("TG".equalsIgnoreCase(normalizedState) || "TELANGANA".equalsIgnoreCase(normalizedState)) {
                return jurisdictionRepository.findByJurisdictionCode(SELLER_DEFAULT_JURISDICTION)
                        .orElseThrow(() -> new UnsupportedTaxJurisdictionException("Primary jurisdiction IN-TG not configured"));
            } else {
                return jurisdictionRepository.findByJurisdictionCode(INTER_STATE_JURISDICTION)
                        .orElseThrow(() -> new UnsupportedTaxJurisdictionException("Inter-state jurisdiction IN-INTER not configured"));
            }
        }

        // 3. Country-level jurisdiction lookup (e.g. GB, DE)
        List<TaxJurisdictionEntity> countryJurisdictions = jurisdictionRepository.findByCountryCode(normalizedCountry);
        Optional<TaxJurisdictionEntity> activeCountryJurisdiction = countryJurisdictions.stream()
                .filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus()))
                .filter(j -> j.getStateRegionCode() == null || j.getStateRegionCode().isBlank())
                .findFirst();

        if (activeCountryJurisdiction.isPresent()) {
            return activeCountryJurisdiction.get();
        }

        // 4. Fallback to GLOBAL_DEFAULT for international export
        Optional<TaxJurisdictionEntity> globalFallback = jurisdictionRepository.findByJurisdictionCode(GLOBAL_DEFAULT_JURISDICTION)
                .filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus()));

        if (globalFallback.isPresent()) {
            log.info("Resolved jurisdiction for country={}, state={} to global fallback={}", 
                    normalizedCountry, normalizedState, GLOBAL_DEFAULT_JURISDICTION);
            return globalFallback.get();
        }

        log.warn("Unsupported tax jurisdiction: country={}, state={}", normalizedCountry, normalizedState);
        throw new UnsupportedTaxJurisdictionException(
                "No supported or active tax jurisdiction found for country: " + normalizedCountry + 
                (normalizedState != null ? ", state: " + normalizedState : ""));
    }

    @Override
    @Transactional(readOnly = true)
    public TaxJurisdictionEntity resolveForBillingAccount(Long billingAccountId) {
        if (billingAccountId == null) {
            return resolveJurisdiction("IN", "TG", null);
        }

        Optional<TaxProfileEntity> profileOpt = profileRepository.findByBillingAccountId(billingAccountId);
        if (profileOpt.isPresent()) {
            TaxProfileEntity profile = profileOpt.get();
            return resolveJurisdiction(profile.getCountryCode(), profile.getStateRegionCode(), profile.getPostalCode());
        }

        // Default to seller registered location if no customer profile exists yet
        return resolveJurisdiction("IN", "TG", null);
    }
}

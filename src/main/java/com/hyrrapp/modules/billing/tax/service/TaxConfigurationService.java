package com.hyrrapp.modules.billing.tax.service;

import com.hyrrapp.modules.billing.dto.tax.*;
import com.hyrrapp.modules.billing.entity.TaxRuleStatus;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface TaxConfigurationService {

    List<TaxJurisdictionDto> listJurisdictions();

    TaxJurisdictionDto getJurisdiction(String jurisdictionCode);

    TaxJurisdictionDto createJurisdiction(TaxJurisdictionDto dto, Authentication auth);

    TaxJurisdictionDto updateJurisdiction(Long id, TaxJurisdictionDto dto, Authentication auth);

    List<TaxRuleResponseDto> listRules(String jurisdictionCode, TaxRuleStatus status);

    TaxRuleResponseDto getRule(Long id);

    TaxRuleResponseDto createRule(TaxRuleRequestDto request, Authentication auth);

    TaxRuleResponseDto publishRule(Long id, Authentication auth);

    TaxRuleResponseDto retireRule(Long id, Authentication auth);

    TaxCalculationResultDto simulateCalculation(TaxSimulationRequestDto request);

    TaxOperationalMetricsDto getOperationalMetrics();
}

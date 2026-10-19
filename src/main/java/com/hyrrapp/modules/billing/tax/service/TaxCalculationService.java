package com.hyrrapp.modules.billing.tax.service;

import com.hyrrapp.modules.billing.dto.tax.TaxCalculationRequestDto;
import com.hyrrapp.modules.billing.dto.tax.TaxCalculationResultDto;

public interface TaxCalculationService {

    /**
     * Authoritative tax calculation. Calculates and records immutable audit provenance.
     */
    TaxCalculationResultDto calculateTax(TaxCalculationRequestDto request);

    /**
     * Quote / preview tax calculation without persisting audit records.
     */
    TaxCalculationResultDto previewTax(TaxCalculationRequestDto request);
}

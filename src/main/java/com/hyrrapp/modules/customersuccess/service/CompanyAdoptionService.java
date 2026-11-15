package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.customersuccess.dto.AdoptionSignalDto;
import com.hyrrapp.modules.customersuccess.dto.AdoptionTrendDto;
import com.hyrrapp.modules.customersuccess.dto.CompanyAdoptionSummaryDto;
import com.hyrrapp.modules.customersuccess.dto.IngestAdoptionSignalRequest;

import java.util.List;

public interface CompanyAdoptionService {
    AdoptionSignalDto ingestSignal(IngestAdoptionSignalRequest request);
    CompanyAdoptionSummaryDto getCompanyAdoptionSummary(Long companyId, String period);
    AdoptionTrendDto getAdoptionTrend(Long companyId, String metricKey, String period);
    List<AdoptionSignalDto> collectAuthoritativeSignalsForCompany(Long companyId);
}


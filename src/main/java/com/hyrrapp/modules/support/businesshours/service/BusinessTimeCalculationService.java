package com.hyrrapp.modules.support.businesshours.service;

import com.hyrrapp.modules.support.businesshours.dto.BusinessTimeCalculationRequest;
import com.hyrrapp.modules.support.businesshours.dto.BusinessTimeCalculationResultDto;

import java.time.Instant;

public interface BusinessTimeCalculationService {

    boolean isBusinessTime(Instant instant, String scheduleId);

    Instant getNextBusinessTime(Instant instant, String scheduleId);

    long calculateBusinessMinutesBetween(Instant start, Instant end, String scheduleId);

    Instant addBusinessMinutes(Instant start, long businessMinutes, String scheduleId);

    BusinessTimeCalculationResultDto previewCalculation(BusinessTimeCalculationRequest request);
}


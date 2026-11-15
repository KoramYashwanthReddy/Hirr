package com.hyrrapp.modules.support.ticket.priority.service;

import com.hyrrapp.modules.support.ticket.priority.dto.*;

import java.util.List;
import java.util.Optional;

public interface TicketPriorityClassificationService {

    PriorityClassificationSummaryDto getSummary();

    ClassificationOptionsDto getOptions(boolean isSupportAgent);

    List<PriorityDefinitionDto> getPriorities();

    List<SeverityDefinitionDto> getSeverities();

    List<UrgencyDefinitionDto> getUrgencies();

    List<ImpactDefinitionDto> getImpacts();

    Optional<PriorityDefinitionDto> getPriorityByCode(String code);

    Optional<SeverityDefinitionDto> getSeverityByCode(String code);

    Optional<UrgencyDefinitionDto> getUrgencyByCode(String code);

    Optional<ImpactDefinitionDto> getImpactByCode(String code);

    PriorityRecommendationResultDto recommendPriority(String severityCode, String urgencyCode, String impactCode);

    void validateClassificationValues(String priority, String severity, String urgency, String customerImpact, boolean isSupportAgent);

    void validateCustomerReportedValues(String customerReportedUrgency, String customerReportedImpact, String companyId);

    PriorityDefinitionDto createPriority(CreateClassificationDefinitionRequest request);

    SeverityDefinitionDto createSeverity(CreateClassificationDefinitionRequest request);

    UrgencyDefinitionDto createUrgency(CreateClassificationDefinitionRequest request);

    ImpactDefinitionDto createImpact(CreateClassificationDefinitionRequest request);

    void toggleActiveStatus(String dimension, String code, boolean active);
}


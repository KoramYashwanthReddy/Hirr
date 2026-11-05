package com.hyrrapp.modules.billing.security.abuse;

import com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface BillingSecurityIncidentService {

    BillingSecurityIncidentDto recordIncident(BillingSecurityIncidentDto dto);

    Page<BillingSecurityIncidentDto> searchIncidents(
            String status,
            String severity,
            String incidentType,
            String tenantId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    );

    BillingSecurityIncidentDto getIncident(String incidentId);

    BillingSecurityIncidentDto updateInvestigationStatus(
            String incidentId,
            UpdateIncidentStatusRequest request,
            String operator
    );

    BillingSecurityMetricsDto getMetrics();
}


package com.hyrrapp.common.observability.service;

import com.hyrrapp.common.observability.dto.AcknowledgeAlertRequest;
import com.hyrrapp.common.observability.dto.AlertLifecycleEventDto;
import com.hyrrapp.common.observability.dto.AlertOccurrenceDto;
import com.hyrrapp.common.observability.dto.AlertRuleDto;
import com.hyrrapp.common.observability.dto.CreateAlertRuleRequest;
import com.hyrrapp.common.observability.dto.ResolveAlertRequest;
import com.hyrrapp.common.observability.dto.UpdateAlertRuleRequest;

import java.util.List;

public interface SupportAlertManagementService {

    List<AlertRuleDto> getAllRules();

    AlertRuleDto getRule(String ruleId);

    AlertRuleDto createRule(CreateAlertRuleRequest request, String actor);

    AlertRuleDto updateRule(String ruleId, UpdateAlertRuleRequest request, String actor);

    List<AlertOccurrenceDto> getAlertOccurrences(String status, String severity);

    AlertOccurrenceDto getAlertOccurrence(String alertId);

    AlertOccurrenceDto acknowledgeAlert(String alertId, String actor, AcknowledgeAlertRequest request);

    AlertOccurrenceDto resolveAlert(String alertId, String actor, ResolveAlertRequest request);

    AlertOccurrenceDto suppressAlert(String alertId, String actor, String reason);

    List<AlertLifecycleEventDto> getAlertLifecycleEvents(String alertId);

    AlertOccurrenceDto evaluateRule(String ruleId, Double metricValue);
}


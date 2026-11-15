package com.hyrrapp.common.slo.service;

import com.hyrrapp.common.slo.dto.*;

import java.util.List;

public interface SloReliabilityService {
    SloCatalogDto getCatalog();
    SloSummaryDto getSummary();

    List<SliDefinitionDto> listSlis(String workflow, String measurementType);
    SliDefinitionDto getSliById(String sliId);
    SliDefinitionDto createSli(CreateSliRequest request, String actor, String actorRole);

    List<SloDefinitionDto> listSlos(String approvalStatus, String criticality, String status);
    SloDefinitionDto getSloById(String sloId);
    SloDefinitionDto createSlo(CreateSloRequest request, String actor, String actorRole);
    SloDefinitionDto approveSlo(String sloId, ApproveSloRequest request, String actor, String actorRole);

    List<SloEvaluationDto> listEvaluations(String sloId, String reliabilityState);
    SloEvaluationDto evaluateSlo(EvaluateSloRequest request, String actor, String actorRole);

    List<SloAlertRuleDto> listAlertRules(String sloId, String severity);

    List<SloAlertDto> listAlerts(String state, String severity, String sloId);
    SloAlertDto getAlertById(String alertId);
    SloAlertDto acknowledgeAlert(String alertId, AcknowledgeAlertRequest request, String actor, String actorRole);
    SloAlertDto resolveAlert(String alertId, ResolveAlertRequest request, String actor, String actorRole);

    List<SloAuditLedgerDto> getAuditLedger();
}


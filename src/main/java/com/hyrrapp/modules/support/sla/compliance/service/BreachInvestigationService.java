package com.hyrrapp.modules.support.sla.compliance.service;

import com.hyrrapp.modules.support.sla.compliance.investigation.dto.*;

import java.util.List;
import java.util.Optional;

public interface BreachInvestigationService {

    BreachInvestigationDto createInvestigation(CreateInvestigationRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    BreachInvestigationDto updateInvestigation(String investigationId, UpdateInvestigationRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    BreachInvestigationDto assignInvestigator(String investigationId, AssignInvestigatorRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    BreachInvestigationDto transitionStatus(String investigationId, InvestigationStatus targetStatus, String reason, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    BreachInvestigationDto reviewInvestigation(String investigationId, ReviewInvestigationRequest request, Long reviewerId, String reviewerName, String reviewerRole, String callerCompanyScope);

    BreachInvestigationDto completeInvestigation(String investigationId, String completionNotes, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    BreachInvestigationDto cancelInvestigation(String investigationId, String cancelReason, Long callerUserId, String callerName, String callerRole, String callerCompanyScope);

    Optional<BreachInvestigationDto> getInvestigationById(String investigationId, String callerCompanyScope);

    Optional<BreachInvestigationDto> getInvestigationByBreachId(String breachId, String callerCompanyScope);

    List<BreachInvestigationDto> listInvestigations(InvestigationStatus status, BreachCauseClassification cause, String ticketReference, String companyId, int page, int size, String callerCompanyScope);

    List<InvestigationHistoryDto> getInvestigationHistory(String investigationId, String callerCompanyScope);
}


package com.hyrrapp.modules.support.monitoring.service;

import com.hyrrapp.modules.support.monitoring.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface FailureInvestigationService {
    InvestigationDto createInvestigation(CreateInvestigationRequest request, String performedBy);
    Optional<InvestigationDto> getInvestigationById(String investigationId);
    Page<InvestigationDto> getInvestigations(String status, String failureCategory, Long tenantId, Pageable pageable);
    InvestigationDto updateInvestigation(String investigationId, UpdateInvestigationRequest request, String performedBy);
    InvestigationNoteDto addNote(String investigationId, AddInvestigationNoteRequest request, String performedBy);
    InvestigationDto resolveInvestigation(String investigationId, ResolveInvestigationRequest request, String performedBy);
    InvestigationDto reopenInvestigation(String investigationId, String reason, String performedBy);
}


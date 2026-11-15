package com.hyrrapp.modules.support.technical.troubleshooting.service;

import com.hyrrapp.modules.support.technical.troubleshooting.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface DiagnosticTroubleshootingService {

    DiagnosticErrorObservationDto recordErrorObservation(CreateErrorObservationRequest request, String createdBy);

    Page<DiagnosticErrorObservationDto> searchErrors(String category, String status, String serviceComponent,
                                                     String caseId, Integer httpStatus, String query, Pageable pageable);

    DiagnosticErrorObservationDto getErrorObservation(String errorId);

    DiagnosticErrorObservationDto associateErrorWithCase(String errorId, String caseId, String actorId, String actorName, String actorRole);

    List<DiagnosticErrorObservationDto> listErrorsForCase(String caseId);

    List<TroubleshootingPlaybookDto> listActivePlaybooks(String category);

    TroubleshootingPlaybookDto getPlaybook(String playbookId);

    TroubleshootingAttemptDto startTroubleshootingAttempt(StartTroubleshootingAttemptRequest request, String engineerId, String engineerName);

    TroubleshootingStepResultDto recordStepResult(String attemptId, RecordStepResultRequest request, String engineerId);

    TroubleshootingAttemptDto completeTroubleshootingAttempt(String attemptId, CompleteTroubleshootingAttemptRequest request,
                                                             String engineerId, String engineerName, String actorRole);

    TroubleshootingAttemptDto cancelTroubleshootingAttempt(String attemptId, String reason,
                                                           String engineerId, String engineerName, String actorRole);

    TroubleshootingAttemptDto getTroubleshootingAttempt(String attemptId);

    List<TroubleshootingAttemptDto> listAttemptsForCase(String caseId);

    TroubleshootingSummaryDto getTroubleshootingSummary();
}


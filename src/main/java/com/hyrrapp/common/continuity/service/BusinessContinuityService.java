package com.hyrrapp.common.continuity.service;

import com.hyrrapp.common.continuity.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;

public interface BusinessContinuityService {

    ContinuityCatalogDto getCatalog();

    ContinuitySummaryDto getSummary(UserPrincipal principal);

    List<ContinuityBiaFunctionDto> listBiaFunctions(String tier, UserPrincipal principal);

    List<ContinuityRecoveryObjectiveDto> listRecoveryObjectives(String approvalStatus, UserPrincipal principal);

    ContinuityRecoveryObjectiveDto approveRecoveryObjective(String objectiveId, ApproveObjectiveRequest request, UserPrincipal principal);

    List<ContinuityBackupInventoryDto> listBackupInventories(String scope, UserPrincipal principal);

    ContinuityBackupInventoryDto verifyBackupArtifact(String inventoryId, VerifyBackupRequest request, UserPrincipal principal);

    List<ContinuityScenarioDto> listScenarios(String severity, UserPrincipal principal);

    List<ContinuityRunbookDto> listRunbooks(UserPrincipal principal);

    ContinuityRunbookDto getRunbook(String runbookId, UserPrincipal principal);

    List<ContinuityDrillDto> listDrills(String scenarioCode, UserPrincipal principal);

    ContinuityDrillDto executeRecoveryDrill(ExecuteDrillRequest request, UserPrincipal principal);

    List<ContinuityReadinessCheckDto> listReadinessChecks(String status, UserPrincipal principal);

    ContinuityReadinessCheckDto updateReadinessCheck(String checkId, UpdateReadinessCheckRequest request, UserPrincipal principal);

    List<ContinuityAuditLedgerDto> getAuditLedger(String entityId, UserPrincipal principal);
}

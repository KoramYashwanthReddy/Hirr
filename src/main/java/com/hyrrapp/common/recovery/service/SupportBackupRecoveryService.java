package com.hyrrapp.common.recovery.service;

import com.hyrrapp.common.recovery.dto.*;

import java.util.List;

public interface SupportBackupRecoveryService {
    BackupRecoveryCatalogDto getCatalog();
    RecoveryReadinessSummaryDto getReadinessSummary();
    List<BackupPolicyDto> listPolicies();
    BackupPolicyDto getPolicy(String policyId);
    BackupPolicyDto createPolicy(CreateBackupPolicyRequest request, String actor);
    BackupPolicyDto updatePolicy(String policyId, UpdateBackupPolicyRequest request, String actor);
    List<BackupExecutionDto> listExecutions();
    BackupExecutionDto triggerBackup(TriggerBackupRequest request, String actor);
    List<RecoveryObjectiveDto> listObjectives();
    RecoveryObjectiveDto updateObjective(String objectiveId, UpdateRecoveryObjectiveRequest request, String actor);
    List<RecoveryPlanDto> listRecoveryPlans();
    RecoveryPlanDto getRecoveryPlan(String planId);
    RecoveryPlanDto createRecoveryPlan(CreateRecoveryPlanRequest request, String actor);
    RecoveryPlanDto approveRecoveryPlan(String planId, ApproveRecoveryPlanRequest request, String approver);
    List<RecoveryDrillDto> listRecoveryDrills();
    RecoveryDrillDto executeRecoveryDrill(ExecuteRecoveryDrillRequest request, String actor);
}


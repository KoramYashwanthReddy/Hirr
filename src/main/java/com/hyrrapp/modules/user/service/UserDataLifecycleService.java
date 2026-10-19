package com.hyrrapp.modules.user.service;

import com.hyrrapp.modules.user.dto.lifecycle.*;

import java.util.List;

public interface UserDataLifecycleService {

    // --- Consent Management ---
    List<ConsentPreferenceDto> getConsents(Long userId);

    List<ConsentPreferenceDto> updateConsents(Long userId, UpdateConsentRequest request, String ipAddress, String userAgent);

    List<ConsentHistoryDto> getConsentHistory(Long userId);

    // --- Personal Data Inventory ---
    DataInventoryDto.InventoryListResponse getDataInventory(Long userId);

    // --- Personal Data Access & Export ---
    DataExportRequestDto requestDataExport(Long userId);

    DataExportRequestDto getDataExportStatus(Long userId, Long exportId);

    byte[] downloadDataExport(Long userId, String token);

    List<DataExportRequestDto> getUserDataExports(Long userId);

    // --- Account Deletion Lifecycle ---
    DeletionRequestDto requestAccountDeletion(Long userId, CreateDeletionRequest request);

    DeletionRequestDto getDeletionStatus(Long userId);

    DeletionRequestDto cancelDeletionRequest(Long userId);

    void executeAccountDeletion(Long userId, String operatorEmail);

    // --- Personal Data Correction ---
    CorrectionRequestDto submitCorrectionRequest(Long userId, CreateCorrectionRequest request);

    List<CorrectionRequestDto> getUserCorrectionRequests(Long userId);

    // --- Unified Privacy Requests ---
    List<PrivacyRequestSummaryDto> getAllPrivacyRequests(Long userId);

    // --- Retention & Maintenance ---
    int cleanupExpiredExports();

    int processEligibleDeletions();
}

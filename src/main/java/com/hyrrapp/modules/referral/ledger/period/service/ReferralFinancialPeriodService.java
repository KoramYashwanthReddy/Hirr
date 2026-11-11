package com.hyrrapp.modules.referral.ledger.period.service;

import com.hyrrapp.modules.referral.ledger.period.dto.*;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface ReferralFinancialPeriodService {

    FinancialPeriodDto createFinancialPeriod(CreateFinancialPeriodRequest request, Authentication authentication);

    LedgerPeriodSnapshotDto closeFinancialPeriod(String periodReference, CloseFinancialPeriodRequest request, Authentication authentication);

    FinancialPeriodDto reopenFinancialPeriod(String periodReference, ReopenFinancialPeriodRequest request, Authentication authentication);

    HistoricalBalanceVerificationDto verifyHistoricalBalance(String periodReference, VerifyHistoricalBalanceRequest request, Authentication authentication);

    FinancialPeriodDto getPeriodByReference(String periodReference, Authentication authentication);

    Page<FinancialPeriodDto> searchPeriods(Long companyId, FinancialPeriodStatus status, Pageable pageable, Authentication authentication);

    LedgerPeriodSnapshotDto getSnapshotByReference(String snapshotReference, Authentication authentication);

    LedgerPeriodSnapshotDto getLatestSnapshotForPeriod(String periodReference, Authentication authentication);

    List<LedgerPeriodSnapshotDto> getSnapshotsForPeriod(String periodReference, Authentication authentication);

    List<HistoricalBalanceVerificationDto> getVerificationsForPeriod(String periodReference, Authentication authentication);

    List<FinancialPeriodAuditLogDto> getAuditLogsForPeriod(String periodReference, Authentication authentication);
}


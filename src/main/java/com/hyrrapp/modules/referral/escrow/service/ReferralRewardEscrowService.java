package com.hyrrapp.modules.referral.escrow.service;

import com.hyrrapp.modules.referral.escrow.dto.*;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface ReferralRewardEscrowService {

    ReferralRewardEscrowAllocationDto allocateRewardEscrow(Long companyId, AllocateRewardEscrowRequest request, Authentication authentication);

    ReferralRewardEscrowAllocationDto getEscrowAllocationById(Long companyId, Long allocationId, Authentication authentication);

    ReferralRewardEscrowAllocationDto getEscrowAllocationByReference(Long companyId, String allocationReference, Authentication authentication);

    ReferralPendingPayableDto getPendingPayableById(Long companyId, Long payableId, Authentication authentication);

    ReferralPendingPayableDto getPendingPayableByReference(Long companyId, String payableReference, Authentication authentication);

    Page<ReferralRewardEscrowAllocationDto> searchEscrowAllocations(
            Long companyId,
            Long campaignId,
            Long beneficiaryUserId,
            EscrowAllocationStatus status,
            Pageable pageable,
            Authentication authentication
    );

    Page<ReferralPendingPayableDto> searchPendingPayables(
            Long companyId,
            Long campaignId,
            Long beneficiaryUserId,
            PendingPayableStatus status,
            Pageable pageable,
            Authentication authentication
    );

    Page<EscrowAuditLogDto> getEscrowAuditLogs(
            Long companyId,
            Long allocationId,
            Pageable pageable,
            Authentication authentication
    );
}


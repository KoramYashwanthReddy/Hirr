package com.hyrrapp.modules.billing.seat;

import com.hyrrapp.modules.billing.seat.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface CompanySeatService {

    CompanySeatInventoryDto getSeatInventory(Long companyId, Authentication auth);

    List<CompanySeatAllocationDto> getAllocations(Long companyId, SeatAllocationStatus status, Authentication auth);

    CompanySeatAllocationDto allocateSeat(Long companyId, AllocateSeatRequest request, Authentication auth);

    CompanySeatAllocationDto releaseSeat(Long companyId, Long allocationId, ReleaseSeatRequest request, Authentication auth);

    CompanySeatAllocationDto reassignSeat(Long companyId, Long allocationId, ReassignSeatRequest request, Authentication auth);

    List<EligibleMemberDto> getEligibleMembers(Long companyId, Authentication auth);

    List<CompanySeatAllocationHistoryDto> getAllocationHistory(Long companyId, Authentication auth);

    CompanySeatInventoryDto updateSeatPolicy(Long companyId, UpdateSeatPolicyRequest request, Authentication auth);

    void releaseSeatForMember(Long companyId, Long companyMemberId, String reason);

    Page<SuperAdminSeatDirectoryItemDto> getSuperAdminSeatDirectory(String search, Boolean overAllocated, Pageable pageable);

    SuperAdminSeatDetailsDto getSuperAdminSeatDetails(Long companyId);

    CompanySeatInventoryDto adjustSeatLimit(Long companyId, AdjustSeatLimitRequest request, Authentication auth);

    CompanySeatInventoryDto reconcileSeatAllocations(Long companyId, Authentication auth);
}

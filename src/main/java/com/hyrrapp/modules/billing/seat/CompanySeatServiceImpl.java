package com.hyrrapp.modules.billing.seat;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.seat.dto.*;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationHistoryRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatPolicyRepository;
import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.InvitationStatus;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CompanySeatServiceImpl implements CompanySeatService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyInvitationRepository companyInvitationRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final CompanySeatPolicyRepository seatPolicyRepository;
    private final CompanySeatAllocationRepository seatAllocationRepository;
    private final CompanySeatAllocationHistoryRepository seatAllocationHistoryRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.capability.PlanCapabilityRepository planCapabilityRepository;

    public void setPlanCapabilityRepository(com.hyrrapp.modules.billing.capability.PlanCapabilityRepository planCapabilityRepository) {
        this.planCapabilityRepository = planCapabilityRepository;
    }

    // Concurrency control per organization for atomic allocation
    private final ConcurrentHashMap<Long, Object> companyLocks = new ConcurrentHashMap<>();

    @Override
    @Transactional(readOnly = true)
    public CompanySeatInventoryDto getSeatInventory(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        return calculateInventory(companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanySeatAllocationDto> getAllocations(Long companyId, SeatAllocationStatus status, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        List<CompanySeatAllocationEntity> list;
        if (status != null) {
            list = seatAllocationRepository.findByCompanyIdAndStatus(companyId, status);
        } else {
            list = seatAllocationRepository.findByCompanyId(companyId);
        }
        return list.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CompanySeatAllocationDto allocateSeat(Long companyId, AllocateSeatRequest request, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        Object lock = companyLocks.computeIfAbsent(companyId, k -> new Object());
        synchronized (lock) {
            Company company = companyRepository.findById(companyId)
                    .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));

            CompanyMember member = companyMemberRepository.findById(request.getCompanyMemberId())
                    .orElseThrow(() -> new IneligibleSeatMemberException("Company member not found: " + request.getCompanyMemberId()));

            if (!companyId.equals(member.getCompany().getId())) {
                throw new IneligibleSeatMemberException("Member does not belong to this organization");
            }

            if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
                throw new IneligibleSeatMemberException("Only ACTIVE company members are eligible for seat allocation");
            }

            // Check duplicate active allocation
            if (seatAllocationRepository.existsByCompanyIdAndCompanyMemberIdAndStatus(companyId, member.getId(), SeatAllocationStatus.ALLOCATED)
                    || seatAllocationRepository.existsByCompanyIdAndUserIdAndStatus(companyId, member.getUser().getId(), SeatAllocationStatus.ALLOCATED)) {
                throw new DuplicateSeatAllocationException("Member " + member.getUser().getEmail() + " already has an active seat allocation");
            }

            // Check seat capacity
            CompanySeatInventoryDto inventory = calculateInventory(companyId);
            if (!inventory.isUnlimited()) {
                int consumed = inventory.getAllocatedSeats() + inventory.getReservedSeats();
                if (consumed >= inventory.getTotalSeats()) {
                    throw new SeatCapacityExceededException(
                            String.format("Seat capacity exceeded for company %s. Total: %d, Allocated: %d, Reserved: %d",
                                    company.getName(), inventory.getTotalSeats(), inventory.getAllocatedSeats(), inventory.getReservedSeats())
                    );
                }
            }

            // Billing context
            Optional<BillingAccountEntity> billingAccOpt = billingAccountRepository.findByCompanyId(companyId);
            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);

            String seatType = (request.getSeatType() != null && !request.getSeatType().isBlank())
                    ? request.getSeatType()
                    : "RECRUITER_SEAT";

            CompanySeatAllocationEntity allocation = CompanySeatAllocationEntity.builder()
                    .company(company)
                    .billingAccount(billingAccOpt.orElse(null))
                    .subscription(subOpt.orElse(null))
                    .companyMember(member)
                    .user(member.getUser())
                    .seatType(seatType)
                    .status(SeatAllocationStatus.ALLOCATED)
                    .allocatedAt(LocalDateTime.now())
                    .allocatedByUser(actor)
                    .allocatedByEmail(actor.getEmail())
                    .notes(request.getNotes())
                    .build();

            allocation = seatAllocationRepository.save(allocation);

            // Audit history
            CompanySeatAllocationHistoryEntity history = CompanySeatAllocationHistoryEntity.builder()
                    .company(company)
                    .allocation(allocation)
                    .companyMember(member)
                    .user(member.getUser())
                    .action(SeatAllocationAction.ALLOCATED)
                    .actor(actor)
                    .actorEmail(actor.getEmail())
                    .previousStatus(null)
                    .newStatus(SeatAllocationStatus.ALLOCATED)
                    .reason(request.getNotes() != null ? request.getNotes() : "Member seat allocated")
                    .details("Seat " + allocation.getId() + " allocated to member " + member.getUser().getEmail())
                    .build();

            seatAllocationHistoryRepository.save(history);
            log.info("SEAT ALLOCATED: Seat #{} allocated to user {} ({}) in company #{} by {}",
                    allocation.getId(), member.getUser().getId(), member.getUser().getEmail(), companyId, actor.getEmail());

            return toDto(allocation);
        }
    }

    @Override
    @Transactional
    public CompanySeatAllocationDto releaseSeat(Long companyId, Long allocationId, ReleaseSeatRequest request, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        CompanySeatAllocationEntity allocation = seatAllocationRepository.findByIdAndCompanyId(allocationId, companyId)
                .orElseThrow(() -> new IllegalArgumentException("Seat allocation not found: " + allocationId));

        if (allocation.getStatus() != SeatAllocationStatus.ALLOCATED && allocation.getStatus() != SeatAllocationStatus.SUSPENDED) {
            throw new IllegalStateException("Cannot release allocation in status: " + allocation.getStatus());
        }

        SeatAllocationStatus prevStatus = allocation.getStatus();
        allocation.setStatus(SeatAllocationStatus.RELEASED);
        allocation.setReleasedAt(LocalDateTime.now());
        allocation.setReleasedByUser(actor);
        allocation.setReleaseReason(request != null ? request.getReason() : "Manual release");
        allocation = seatAllocationRepository.save(allocation);

        CompanySeatAllocationHistoryEntity history = CompanySeatAllocationHistoryEntity.builder()
                .company(allocation.getCompany())
                .allocation(allocation)
                .companyMember(allocation.getCompanyMember())
                .user(allocation.getUser())
                .action(SeatAllocationAction.RELEASED)
                .actor(actor)
                .actorEmail(actor.getEmail())
                .previousStatus(prevStatus)
                .newStatus(SeatAllocationStatus.RELEASED)
                .reason(allocation.getReleaseReason())
                .details("Seat #" + allocation.getId() + " released by " + actor.getEmail())
                .build();

        seatAllocationHistoryRepository.save(history);
        log.info("SEAT RELEASED: Seat #{} released in company #{} by {}", allocationId, companyId, actor.getEmail());

        return toDto(allocation);
    }

    @Override
    @Transactional
    public CompanySeatAllocationDto reassignSeat(Long companyId, Long allocationId, ReassignSeatRequest request, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        Object lock = companyLocks.computeIfAbsent(companyId, k -> new Object());
        synchronized (lock) {
            CompanySeatAllocationEntity existingAllocation = seatAllocationRepository.findByIdAndCompanyId(allocationId, companyId)
                    .orElseThrow(() -> new IllegalArgumentException("Seat allocation not found: " + allocationId));

            if (existingAllocation.getStatus() != SeatAllocationStatus.ALLOCATED) {
                throw new IllegalStateException("Only active ALLOCATED seats can be reassigned");
            }

            CompanyMember targetMember = companyMemberRepository.findById(request.getTargetCompanyMemberId())
                    .orElseThrow(() -> new IneligibleSeatMemberException("Target company member not found: " + request.getTargetCompanyMemberId()));

            if (!companyId.equals(targetMember.getCompany().getId())) {
                throw new IneligibleSeatMemberException("Target member does not belong to this organization");
            }

            if (targetMember.getStatus() != CompanyMemberStatus.ACTIVE) {
                throw new IneligibleSeatMemberException("Target member is not in ACTIVE status");
            }

            if (seatAllocationRepository.existsByCompanyIdAndCompanyMemberIdAndStatus(companyId, targetMember.getId(), SeatAllocationStatus.ALLOCATED)
                    || seatAllocationRepository.existsByCompanyIdAndUserIdAndStatus(companyId, targetMember.getUser().getId(), SeatAllocationStatus.ALLOCATED)) {
                throw new DuplicateSeatAllocationException("Target member already has an active seat allocation");
            }

            // Release old allocation
            existingAllocation.setStatus(SeatAllocationStatus.RELEASED);
            existingAllocation.setReleasedAt(LocalDateTime.now());
            existingAllocation.setReleasedByUser(actor);
            existingAllocation.setReleaseReason("Reassigned to member " + targetMember.getId() + (request.getReason() != null ? ": " + request.getReason() : ""));
            seatAllocationRepository.save(existingAllocation);

            CompanySeatAllocationHistoryEntity releaseHistory = CompanySeatAllocationHistoryEntity.builder()
                    .company(existingAllocation.getCompany())
                    .allocation(existingAllocation)
                    .companyMember(existingAllocation.getCompanyMember())
                    .user(existingAllocation.getUser())
                    .action(SeatAllocationAction.REASSIGNED)
                    .actor(actor)
                    .actorEmail(actor.getEmail())
                    .previousStatus(SeatAllocationStatus.ALLOCATED)
                    .newStatus(SeatAllocationStatus.RELEASED)
                    .reason(existingAllocation.getReleaseReason())
                    .details("Seat reassigned from " + existingAllocation.getUser().getEmail() + " to " + targetMember.getUser().getEmail())
                    .build();
            seatAllocationHistoryRepository.save(releaseHistory);

            // Create new allocation for target member
            CompanySeatAllocationEntity newAllocation = CompanySeatAllocationEntity.builder()
                    .company(existingAllocation.getCompany())
                    .billingAccount(existingAllocation.getBillingAccount())
                    .subscription(existingAllocation.getSubscription())
                    .companyMember(targetMember)
                    .user(targetMember.getUser())
                    .seatType(existingAllocation.getSeatType())
                    .status(SeatAllocationStatus.ALLOCATED)
                    .allocatedAt(LocalDateTime.now())
                    .allocatedByUser(actor)
                    .allocatedByEmail(actor.getEmail())
                    .notes(request.getNotes() != null ? request.getNotes() : "Reassigned from allocation #" + existingAllocation.getId())
                    .build();

            newAllocation = seatAllocationRepository.save(newAllocation);

            CompanySeatAllocationHistoryEntity newHistory = CompanySeatAllocationHistoryEntity.builder()
                    .company(newAllocation.getCompany())
                    .allocation(newAllocation)
                    .companyMember(targetMember)
                    .user(targetMember.getUser())
                    .action(SeatAllocationAction.ALLOCATED)
                    .actor(actor)
                    .actorEmail(actor.getEmail())
                    .previousStatus(null)
                    .newStatus(SeatAllocationStatus.ALLOCATED)
                    .reason("Reassigned from seat #" + existingAllocation.getId())
                    .details("Seat allocated to " + targetMember.getUser().getEmail())
                    .build();
            seatAllocationHistoryRepository.save(newHistory);

            return toDto(newAllocation);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<EligibleMemberDto> getEligibleMembers(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);

        List<CompanyMember> members = companyMemberRepository.findByCompanyId(companyId);
        List<CompanySeatAllocationEntity> activeAllocations = seatAllocationRepository.findByCompanyIdAndStatus(companyId, SeatAllocationStatus.ALLOCATED);
        Map<Long, CompanySeatAllocationEntity> memberAllocationMap = activeAllocations.stream()
                .collect(Collectors.toMap(a -> a.getCompanyMember().getId(), a -> a, (k1, k2) -> k1));

        return members.stream().map(m -> {
            boolean hasActive = memberAllocationMap.containsKey(m.getId());
            Long allocId = hasActive ? memberAllocationMap.get(m.getId()).getId() : null;
            String name = (m.getUser() != null)
                    ? (m.getUser().getFirstName() != null ? m.getUser().getFirstName() + " " + (m.getUser().getLastName() != null ? m.getUser().getLastName() : "") : m.getUser().getEmail())
                    : "Unknown";
            String email = (m.getUser() != null) ? m.getUser().getEmail() : "";

            return EligibleMemberDto.builder()
                    .companyMemberId(m.getId())
                    .userId(m.getUser() != null ? m.getUser().getId() : null)
                    .name(name.trim())
                    .email(email)
                    .role(m.getRole() != null ? m.getRole().name() : "")
                    .membershipStatus(m.getStatus() != null ? m.getStatus().name() : "")
                    .hasActiveAllocation(hasActive)
                    .activeAllocationId(allocId)
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanySeatAllocationHistoryDto> getAllocationHistory(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        return seatAllocationHistoryRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)
                .stream().map(this::toHistoryDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CompanySeatInventoryDto updateSeatPolicy(Long companyId, UpdateSeatPolicyRequest request, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        CompanySeatPolicyEntity policy = seatPolicyRepository.findByCompanyId(companyId)
                .orElseGet(() -> {
                    Company company = companyRepository.findById(companyId)
                            .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));
                    return CompanySeatPolicyEntity.builder()
                            .company(company)
                            .build();
                });

        if (request.getReserveInvitationSeats() != null) {
            policy.setReserveInvitationSeats(request.getReserveInvitationSeats());
        }
        if (request.getAllowOverAllocation() != null) {
            policy.setAllowOverAllocation(request.getAllowOverAllocation());
        }
        // customSeatLimit can only be adjusted by platform admins, unless caller is admin
        if (request.getCustomSeatLimit() != null && billingOwnershipGuard.isPlatformAdmin(actor)) {
            policy.setCustomSeatLimit(request.getCustomSeatLimit());
        }

        policy = seatPolicyRepository.save(policy);
        return calculateInventory(companyId, policy);
    }

    @Override
    @Transactional
    public void releaseSeatForMember(Long companyId, Long companyMemberId, String reason) {
        List<CompanySeatAllocationEntity> active = seatAllocationRepository.findByCompanyMemberIdAndStatus(companyMemberId, SeatAllocationStatus.ALLOCATED);
        for (CompanySeatAllocationEntity alloc : active) {
            alloc.setStatus(SeatAllocationStatus.REVOKED);
            alloc.setReleasedAt(LocalDateTime.now());
            alloc.setReleaseReason("Membership terminated: " + reason);
            seatAllocationRepository.save(alloc);

            CompanySeatAllocationHistoryEntity history = CompanySeatAllocationHistoryEntity.builder()
                    .company(alloc.getCompany())
                    .allocation(alloc)
                    .companyMember(alloc.getCompanyMember())
                    .user(alloc.getUser())
                    .action(SeatAllocationAction.REVOKED)
                    .actor(null)
                    .actorEmail("SYSTEM_OFFBOARDING")
                    .previousStatus(SeatAllocationStatus.ALLOCATED)
                    .newStatus(SeatAllocationStatus.REVOKED)
                    .reason(alloc.getReleaseReason())
                    .details("Seat automatically revoked due to company member departure")
                    .build();
            seatAllocationHistoryRepository.save(history);
            log.info("SEAT REVOKED ON MEMBER OFFBOARDING: Seat #{} revoked for member #{} in company #{}", alloc.getId(), companyMemberId, companyId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SuperAdminSeatDirectoryItemDto> getSuperAdminSeatDirectory(String search, Boolean overAllocated, Pageable pageable) {
        Page<Company> companies = companyRepository.findAll(pageable);
        List<SuperAdminSeatDirectoryItemDto> items = new ArrayList<>();

        for (Company comp : companies.getContent()) {
            CompanySeatInventoryDto inv = calculateInventory(comp.getId());
            if (overAllocated != null && overAllocated && !inv.isOverAllocated()) {
                continue;
            }
            if (search != null && !search.isBlank()) {
                String q = search.toLowerCase();
                boolean matches = (comp.getName() != null && comp.getName().toLowerCase().contains(q))
                        || (comp.getDomain() != null && comp.getDomain().toLowerCase().contains(q));
                if (!matches) continue;
            }

            items.add(SuperAdminSeatDirectoryItemDto.builder()
                    .companyId(comp.getId())
                    .companyName(comp.getName())
                    .companySlug(comp.getDomain())
                    .billingAccountId(inv.getBillingAccountId())
                    .planName(inv.getPlanName())
                    .totalSeats(inv.getTotalSeats())
                    .allocatedSeats(inv.getAllocatedSeats())
                    .reservedSeats(inv.getReservedSeats())
                    .availableSeats(inv.getAvailableSeats())
                    .utilizationPercentage(inv.getUtilizationPercentage())
                    .isOverAllocated(inv.isOverAllocated())
                    .reserveInvitationSeats(inv.isReserveInvitationSeats())
                    .customSeatLimit(inv.getCustomSeatLimit())
                    .build());
        }

        return new PageImpl<>(items, pageable, companies.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public SuperAdminSeatDetailsDto getSuperAdminSeatDetails(Long companyId) {
        CompanySeatInventoryDto inventory = calculateInventory(companyId);
        List<CompanySeatAllocationDto> activeAllocations = seatAllocationRepository.findByCompanyIdAndStatus(companyId, SeatAllocationStatus.ALLOCATED)
                .stream().map(this::toDto).collect(Collectors.toList());
        List<CompanySeatAllocationHistoryDto> recentHistory = seatAllocationHistoryRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)
                .stream().limit(50).map(this::toHistoryDto).collect(Collectors.toList());

        long pendingInvitations = companyInvitationRepository.findByCompanyIdAndStatus(companyId, InvitationStatus.PENDING)
                .stream().filter(i -> i.getExpiresAt() == null || i.getExpiresAt().isAfter(LocalDateTime.now()))
                .count();

        return SuperAdminSeatDetailsDto.builder()
                .inventory(inventory)
                .activeAllocations(activeAllocations)
                .recentHistory(recentHistory)
                .pendingInvitationsCount((int) pendingInvitations)
                .build();
    }

    @Override
    @Transactional
    public CompanySeatInventoryDto adjustSeatLimit(Long companyId, AdjustSeatLimitRequest request, Authentication auth) {
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        if (!billingOwnershipGuard.isPlatformAdmin(actor)) {
            throw new TenantAccessViolationException("Only Platform Super Admins can adjust custom seat limits");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));

        CompanySeatPolicyEntity policy = seatPolicyRepository.findByCompanyId(companyId)
                .orElseGet(() -> CompanySeatPolicyEntity.builder().company(company).build());

        policy.setCustomSeatLimit(request.getNewSeatLimit());
        policy = seatPolicyRepository.save(policy);

        CompanySeatAllocationHistoryEntity history = CompanySeatAllocationHistoryEntity.builder()
                .company(company)
                .action(SeatAllocationAction.CAPACITY_ADJUSTED)
                .actor(actor)
                .actorEmail(actor.getEmail())
                .reason(request.getReason() != null ? request.getReason() : "Super Admin seat limit adjustment")
                .details("Custom seat limit set to " + request.getNewSeatLimit())
                .build();
        seatAllocationHistoryRepository.save(history);

        log.info("SEAT LIMIT ADJUSTED: Company #{} seat limit adjusted to {} by {}", companyId, request.getNewSeatLimit(), actor.getEmail());
        return calculateInventory(companyId, policy);
    }

    @Override
    @Transactional
    public CompanySeatInventoryDto reconcileSeatAllocations(Long companyId, Authentication auth) {
        billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        // Performs reconciliation: cleans up orphan active allocations for deleted or inactive members
        List<CompanySeatAllocationEntity> activeAllocations = seatAllocationRepository.findByCompanyIdAndStatus(companyId, SeatAllocationStatus.ALLOCATED);
        for (CompanySeatAllocationEntity alloc : activeAllocations) {
            CompanyMember member = alloc.getCompanyMember();
            if (member == null || member.getStatus() != CompanyMemberStatus.ACTIVE) {
                alloc.setStatus(SeatAllocationStatus.REVOKED);
                alloc.setReleasedAt(LocalDateTime.now());
                alloc.setReleaseReason("Reconciled: Member is no longer active");
                seatAllocationRepository.save(alloc);
            }
        }
        return calculateInventory(companyId);
    }

    // --- Deterministic Seat Calculation Engine ---
    private CompanySeatInventoryDto calculateInventory(Long companyId) {
        return calculateInventory(companyId, null);
    }

    private CompanySeatInventoryDto calculateInventory(Long companyId, CompanySeatPolicyEntity overridePolicy) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));

        CompanySeatPolicyEntity policy = (overridePolicy != null)
                ? overridePolicy
                : seatPolicyRepository.findByCompanyId(companyId).orElse(null);

        boolean reserveInvitations = policy == null || policy.isReserveInvitationSeats();
        Integer customSeatLimit = policy != null ? policy.getCustomSeatLimit() : null;

        // Resolve subscription & billing context
        Optional<BillingAccountEntity> billingAccOpt = billingAccountRepository.findByCompanyId(companyId);
        Long billingAccountId = billingAccOpt.map(BillingAccountEntity::getId).orElse(null);

        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);
        Long subscriptionId = subOpt.map(SubscriptionEntity::getId).orElse(null);

        String planName = "Free Tier";
        String planTier = "FREE";
        int totalSeats = 1;

        if (customSeatLimit != null) {
            totalSeats = customSeatLimit;
            planName = "Custom (" + (totalSeats == -1 ? "Unlimited" : totalSeats + " seats") + ")";
            planTier = "CUSTOM";
        } else if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            if (sub.getPlanId() != null) {
                Optional<SubscriptionPlanEntity> planEntityOpt = planRepository.findById(sub.getPlanId());
                if (planEntityOpt.isPresent()) {
                    SubscriptionPlanEntity p = planEntityOpt.get();
                    planName = p.getName();
                    planTier = p.getCode();

                    boolean dynamicResolved = false;
                    if (planCapabilityRepository != null) {
                        var capOpt = planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(p.getId(), "recruiter.seats.team_capacity");
                        if (capOpt.isPresent()) {
                            var cap = capOpt.get();
                            if (Boolean.TRUE.equals(cap.getIsUnlimited())) {
                                totalSeats = -1;
                                dynamicResolved = true;
                            } else if (cap.getNumericLimit() != null && cap.getNumericLimit() > 0) {
                                totalSeats = cap.getNumericLimit().intValue();
                                dynamicResolved = true;
                            }
                        }
                    }

                    if (!dynamicResolved && p.getFeatureLimitsJson() != null && !p.getFeatureLimitsJson().isBlank()) {
                        try {
                            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                            java.util.Map<String, Object> map = mapper.readValue(p.getFeatureLimitsJson(), new com.fasterxml.jackson.core.type.TypeReference<java.util.Map<String, Object>>() {});
                            Object val = map.get("recruiter.seats.team_capacity");
                            if (val == null) val = map.get("seats");
                            if (val != null) {
                                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) {
                                    totalSeats = -1;
                                    dynamicResolved = true;
                                } else {
                                    totalSeats = Integer.parseInt(String.valueOf(val));
                                    dynamicResolved = true;
                                }
                            }
                        } catch (Exception ignored) {}
                    }

                    if (!dynamicResolved) {
                        String code = (p.getCode() != null) ? p.getCode().toLowerCase() : "";
                        if (code.contains("enterprise")) {
                            totalSeats = -1; // Unlimited
                        } else if (code.contains("pro") || code.contains("business")) {
                            totalSeats = 10;
                        } else {
                            totalSeats = 3;
                        }
                    }
                } else {
                    totalSeats = 3;
                }
            } else {
                totalSeats = 3;
            }
        } else {
            // Baseline free tier
            totalSeats = (company.getExpectedRecruiters() != null && company.getExpectedRecruiters() > 1)
                    ? company.getExpectedRecruiters()
                    : 1;
        }

        boolean isUnlimited = (totalSeats == -1);

        int allocatedSeats = (int) seatAllocationRepository.countByCompanyIdAndStatus(companyId, SeatAllocationStatus.ALLOCATED);
        int suspendedSeats = (int) seatAllocationRepository.countByCompanyIdAndStatus(companyId, SeatAllocationStatus.SUSPENDED);

        int reservedSeats = 0;
        if (reserveInvitations) {
            reservedSeats = (int) companyInvitationRepository.findByCompanyIdAndStatus(companyId, InvitationStatus.PENDING)
                    .stream()
                    .filter(inv -> inv.getExpiresAt() == null || inv.getExpiresAt().isAfter(LocalDateTime.now()))
                    .count();
        }

        int availableSeats;
        if (isUnlimited) {
            availableSeats = -1;
        } else {
            availableSeats = Math.max(0, totalSeats - allocatedSeats - reservedSeats);
        }

        boolean isOverAllocated = !isUnlimited && (allocatedSeats > totalSeats);
        int overAllocatedCount = isOverAllocated ? (allocatedSeats - totalSeats) : 0;

        double utilizationPercentage = 0.0;
        if (isUnlimited) {
            utilizationPercentage = 0.0;
        } else if (totalSeats > 0) {
            utilizationPercentage = Math.min(100.0, Math.round(((double) (allocatedSeats + reservedSeats) / totalSeats) * 1000.0) / 10.0);
        } else {
            utilizationPercentage = 100.0;
        }

        return CompanySeatInventoryDto.builder()
                .companyId(companyId)
                .companyName(company.getName())
                .billingAccountId(billingAccountId)
                .subscriptionId(subscriptionId)
                .planName(planName)
                .planTier(planTier)
                .totalSeats(totalSeats)
                .allocatedSeats(allocatedSeats)
                .reservedSeats(reservedSeats)
                .availableSeats(availableSeats)
                .suspendedSeats(suspendedSeats)
                .isUnlimited(isUnlimited)
                .isOverAllocated(isOverAllocated)
                .overAllocatedCount(overAllocatedCount)
                .reserveInvitationSeats(reserveInvitations)
                .customSeatLimit(customSeatLimit)
                .utilizationPercentage(utilizationPercentage)
                .allocationPolicy(reserveInvitations ? "RESERVE_INVITATIONS_STRICT" : "ALLOCATED_ONLY")
                .build();
    }

    private CompanySeatAllocationDto toDto(CompanySeatAllocationEntity entity) {
        String memberName = "Unknown";
        String memberEmail = "";
        String role = "";

        if (entity.getCompanyMember() != null) {
            role = entity.getCompanyMember().getRole() != null ? entity.getCompanyMember().getRole().name() : "";
            if (entity.getCompanyMember().getUser() != null) {
                User u = entity.getCompanyMember().getUser();
                memberName = (u.getFirstName() != null) ? u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "") : u.getEmail();
                memberEmail = u.getEmail();
            }
        } else if (entity.getUser() != null) {
            User u = entity.getUser();
            memberName = (u.getFirstName() != null) ? u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "") : u.getEmail();
            memberEmail = u.getEmail();
        }

        return CompanySeatAllocationDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompany() != null ? entity.getCompany().getId() : null)
                .companyMemberId(entity.getCompanyMember() != null ? entity.getCompanyMember().getId() : null)
                .userId(entity.getUser() != null ? entity.getUser().getId() : null)
                .memberName(memberName.trim())
                .memberEmail(memberEmail)
                .memberRole(role)
                .seatType(entity.getSeatType())
                .status(entity.getStatus())
                .allocatedAt(entity.getAllocatedAt())
                .allocatedByEmail(entity.getAllocatedByEmail())
                .releasedAt(entity.getReleasedAt())
                .releaseReason(entity.getReleaseReason())
                .notes(entity.getNotes())
                .build();
    }

    private CompanySeatAllocationHistoryDto toHistoryDto(CompanySeatAllocationHistoryEntity entity) {
        return CompanySeatAllocationHistoryDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompany() != null ? entity.getCompany().getId() : null)
                .allocationId(entity.getAllocation() != null ? entity.getAllocation().getId() : null)
                .companyMemberId(entity.getCompanyMember() != null ? entity.getCompanyMember().getId() : null)
                .userId(entity.getUser() != null ? entity.getUser().getId() : null)
                .action(entity.getAction() != null ? entity.getAction().name() : "")
                .actorEmail(entity.getActorEmail())
                .previousStatus(entity.getPreviousStatus() != null ? entity.getPreviousStatus().name() : null)
                .newStatus(entity.getNewStatus() != null ? entity.getNewStatus().name() : null)
                .reason(entity.getReason())
                .details(entity.getDetails())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

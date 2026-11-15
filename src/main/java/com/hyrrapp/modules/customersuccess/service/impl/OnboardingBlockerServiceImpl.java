package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateBlockerRequest;
import com.hyrrapp.modules.customersuccess.dto.OnboardingBlockerDto;
import com.hyrrapp.modules.customersuccess.dto.ResolveBlockerRequest;
import com.hyrrapp.modules.customersuccess.entity.CompanyOnboardingEntity;
import com.hyrrapp.modules.customersuccess.entity.CompanyOnboardingMilestoneEntity;
import com.hyrrapp.modules.customersuccess.entity.OnboardingBlockerEntity;
import com.hyrrapp.modules.customersuccess.repository.CompanyOnboardingMilestoneRepository;
import com.hyrrapp.modules.customersuccess.repository.CompanyOnboardingRepository;
import com.hyrrapp.modules.customersuccess.repository.OnboardingBlockerRepository;
import com.hyrrapp.modules.customersuccess.service.OnboardingBlockerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OnboardingBlockerServiceImpl implements OnboardingBlockerService {

    private final OnboardingBlockerRepository blockerRepository;
    private final CompanyOnboardingRepository onboardingRepository;
    private final CompanyOnboardingMilestoneRepository milestoneRepository;

    @Override
    @Transactional
    public OnboardingBlockerDto createBlocker(String onboardingId, CreateBlockerRequest request, UserPrincipal principal) {
        CompanyOnboardingEntity onboarding = onboardingRepository.findByOnboardingId(onboardingId)
                .orElseThrow(() -> new IllegalArgumentException("Onboarding not found: " + onboardingId));

        String blockerId = "BLK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;

        String severity = request.getSeverity() != null && !request.getSeverity().isBlank()
                ? request.getSeverity().toUpperCase() : "HIGH";

        OnboardingBlockerEntity blocker = OnboardingBlockerEntity.builder()
                .blockerId(blockerId)
                .onboardingId(onboardingId)
                .milestoneId(request.getMilestoneId())
                .companyId(onboarding.getCompanyId())
                .category(request.getCategory().toUpperCase())
                .description(request.getDescription())
                .severity(severity)
                .status("OPEN")
                .assignedOwnerId(request.getAssignedOwnerId() != null ? request.getAssignedOwnerId() : onboarding.getAssignedOwnerId())
                .assignedOwnerName(request.getAssignedOwnerName() != null ? request.getAssignedOwnerName() : onboarding.getAssignedOwnerName())
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        OnboardingBlockerEntity saved = blockerRepository.save(blocker);

        // Update milestone status if applicable
        if (request.getMilestoneId() != null) {
            milestoneRepository.findByMilestoneId(request.getMilestoneId()).ifPresent(m -> {
                m.setStatus("BLOCKED");
                m.setBlockerDetails(request.getDescription());
                m.setUpdatedAt(LocalDateTime.now());
                milestoneRepository.save(m);
            });
        }

        // Update onboarding status to BLOCKED if severity is HIGH or CRITICAL
        if ("HIGH".equals(severity) || "CRITICAL".equals(severity)) {
            onboarding.setStatus("BLOCKED");
            onboarding.setBlockerSummary(request.getDescription());
            onboarding.setUpdatedAt(LocalDateTime.now());
            onboardingRepository.save(onboarding);
        }

        log.info("Created onboarding blocker {} ({}) for onboarding {}", blockerId, severity, onboardingId);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OnboardingBlockerDto> getBlockers(String onboardingId) {
        return blockerRepository.findByOnboardingIdOrderByCreatedAtDesc(onboardingId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public OnboardingBlockerDto getBlocker(String blockerId) {
        return blockerRepository.findByBlockerId(blockerId)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Blocker not found: " + blockerId));
    }

    @Override
    @Transactional
    public OnboardingBlockerDto resolveBlocker(String blockerId, ResolveBlockerRequest request, UserPrincipal principal) {
        OnboardingBlockerEntity blocker = blockerRepository.findByBlockerId(blockerId)
                .orElseThrow(() -> new IllegalArgumentException("Blocker not found: " + blockerId));

        blocker.setStatus("RESOLVED");
        blocker.setResolutionSummary(request.getResolutionSummary());
        blocker.setResolvedAt(LocalDateTime.now());
        blocker.setUpdatedAt(LocalDateTime.now());

        OnboardingBlockerEntity saved = blockerRepository.save(blocker);

        // Check if other active blockers exist for the milestone
        if (blocker.getMilestoneId() != null) {
            var openMilestoneBlockers = blockerRepository.findByOnboardingIdAndStatusIn(blocker.getOnboardingId(), List.of("OPEN", "IN_PROGRESS"))
                    .stream()
                    .filter(b -> blocker.getMilestoneId().equals(b.getMilestoneId()))
                    .toList();
            if (openMilestoneBlockers.isEmpty()) {
                milestoneRepository.findByMilestoneId(blocker.getMilestoneId()).ifPresent(m -> {
                    if ("BLOCKED".equals(m.getStatus())) {
                        m.setStatus("IN_PROGRESS");
                        m.setUpdatedAt(LocalDateTime.now());
                        milestoneRepository.save(m);
                    }
                });
            }
        }

        // Check if other active blockers exist for the onboarding
        var openOnboardingBlockers = blockerRepository.findByOnboardingIdAndStatusIn(blocker.getOnboardingId(), List.of("OPEN", "IN_PROGRESS"));
        if (openOnboardingBlockers.isEmpty()) {
            onboardingRepository.findByOnboardingId(blocker.getOnboardingId()).ifPresent(o -> {
                if ("BLOCKED".equals(o.getStatus())) {
                    o.setStatus("IN_PROGRESS");
                    o.setBlockerSummary(null);
                    o.setUpdatedAt(LocalDateTime.now());
                    onboardingRepository.save(o);
                }
            });
        }

        log.info("Resolved onboarding blocker {} by user {}", blockerId, principal != null ? principal.getId() : 1L);
        return toDto(saved);
    }

    private OnboardingBlockerDto toDto(OnboardingBlockerEntity entity) {
        return OnboardingBlockerDto.builder()
                .blockerId(entity.getBlockerId())
                .onboardingId(entity.getOnboardingId())
                .milestoneId(entity.getMilestoneId())
                .companyId(entity.getCompanyId())
                .category(entity.getCategory())
                .description(entity.getDescription())
                .severity(entity.getSeverity())
                .status(entity.getStatus())
                .assignedOwnerId(entity.getAssignedOwnerId())
                .assignedOwnerName(entity.getAssignedOwnerName())
                .resolutionSummary(entity.getResolutionSummary())
                .resolvedAt(entity.getResolvedAt())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}


package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import com.hyrrapp.modules.customersuccess.entity.CompanyOnboardingEntity;
import com.hyrrapp.modules.customersuccess.entity.CompanyOnboardingMilestoneEntity;
import com.hyrrapp.modules.customersuccess.entity.CompanyRelationshipEntity;
import com.hyrrapp.modules.customersuccess.repository.*;
import com.hyrrapp.modules.customersuccess.service.CompanyOnboardingService;
import com.hyrrapp.modules.customersuccess.service.OnboardingTemplateService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyOnboardingServiceImpl implements CompanyOnboardingService {

    private final CompanyOnboardingRepository onboardingRepository;
    private final CompanyOnboardingMilestoneRepository milestoneRepository;
    private final OnboardingBlockerRepository blockerRepository;
    private final OnboardingTemplateService templateService;
    private final CompanyRelationshipRepository relationshipRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public CompanyOnboardingDto startOnboarding(StartOnboardingRequest request, UserPrincipal principal) {
        Company company = companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Company not found with id: " + request.getCompanyId()));

        // Idempotency: Prevent duplicate active onboarding for the same company
        List<String> activeStatuses = List.of("NOT_STARTED", "IN_PROGRESS", "BLOCKED");
        if (onboardingRepository.existsByCompanyIdAndStatusIn(request.getCompanyId(), activeStatuses)) {
            throw new IllegalStateException("Active onboarding already exists for company: " + request.getCompanyId());
        }

        // Determine template
        OnboardingTemplateDto templateDto = request.getTemplateId() != null && !request.getTemplateId().isBlank()
                ? templateService.getTemplate(request.getTemplateId())
                : templateService.selectTemplateForCompany(request.getCompanyId());

        String onboardingId = "ONB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;

        // Check related customer-success relationship if available
        var relOpt = relationshipRepository.findByCompanyId(request.getCompanyId());
        String relationshipId = relOpt.map(CompanyRelationshipEntity::getRelationshipId).orElse(null);

        Long ownerId = request.getAssignedOwnerId();
        String ownerName = request.getAssignedOwnerName();
        if (ownerId == null && relOpt.isPresent()) {
            ownerId = relOpt.get().getAssignedOwnerId();
            ownerName = relOpt.get().getAssignedOwnerName();
        }
        if (ownerId == null) {
            ownerId = actorId;
            ownerName = principal != null ? principal.getUsername() : "CS Onboarding Lead";
        }

        LocalDateTime startDate = LocalDateTime.now();
        int maxOffsetDays = templateDto.getMilestones() != null && !templateDto.getMilestones().isEmpty()
                ? templateDto.getMilestones().stream().mapToInt(m -> m.getOffsetDays() != null ? m.getOffsetDays() : 7).max().orElse(30)
                : 30;
        LocalDateTime targetDate = request.getTargetCompletionDate() != null
                ? request.getTargetCompletionDate()
                : startDate.plusDays(maxOffsetDays);

        CompanyOnboardingEntity onboarding = CompanyOnboardingEntity.builder()
                .onboardingId(onboardingId)
                .companyId(request.getCompanyId())
                .relationshipId(relationshipId)
                .templateId(templateDto.getTemplateId())
                .templateVersion(templateDto.getVersion() != null ? templateDto.getVersion() : 1)
                .status("IN_PROGRESS")
                .assignedOwnerId(ownerId)
                .assignedOwnerName(ownerName)
                .startDate(startDate)
                .targetCompletionDate(targetDate)
                .progressPercentage(0)
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        CompanyOnboardingEntity saved = onboardingRepository.save(onboarding);

        // Instantiate milestones from template
        if (templateDto.getMilestones() != null && !templateDto.getMilestones().isEmpty()) {
            List<CompanyOnboardingMilestoneEntity> milestones = new ArrayList<>();
            for (var tMilestone : templateDto.getMilestones()) {
                String mId = "MS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                int offset = tMilestone.getOffsetDays() != null ? tMilestone.getOffsetDays() : 7;

                CompanyOnboardingMilestoneEntity mEntity = CompanyOnboardingMilestoneEntity.builder()
                        .milestoneId(mId)
                        .onboarding(saved)
                        .templateMilestoneId(tMilestone.getMilestoneDefId())
                        .title(tMilestone.getTitle())
                        .description(tMilestone.getDescription())
                        .displayOrder(tMilestone.getDisplayOrder() != null ? tMilestone.getDisplayOrder() : 0)
                        .requiredFlag(Boolean.TRUE.equals(tMilestone.getRequiredFlag()))
                        .status("NOT_STARTED")
                        .assignedOwnerId(ownerId)
                        .assignedOwnerName(ownerName)
                        .targetDate(startDate.plusDays(offset))
                        .createdById(actorId)
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build();
                milestones.add(mEntity);
            }
            milestoneRepository.saveAll(milestones);
            saved.setMilestones(milestones);
        }

        log.info("Started onboarding workflow {} for company {} using template {}", onboardingId, request.getCompanyId(), templateDto.getTemplateId());
        return toDto(saved, company.getName(), templateDto.getName());
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyOnboardingDto getOnboarding(String onboardingId) {
        CompanyOnboardingEntity entity = onboardingRepository.findByOnboardingId(onboardingId)
                .orElseThrow(() -> new IllegalArgumentException("Onboarding not found: " + onboardingId));
        return populateNamesAndToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyOnboardingDto getOnboardingForCompany(Long companyId) {
        return onboardingRepository.findFirstByCompanyIdAndStatusIn(companyId, List.of("NOT_STARTED", "IN_PROGRESS", "BLOCKED"))
                .or(() -> onboardingRepository.findByCompanyId(companyId).stream().findFirst())
                .map(this::populateNamesAndToDto)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CompanyOnboardingDto> searchOnboardings(String query, String status, Long companyId, Long ownerId, Pageable pageable) {
        return onboardingRepository.searchOnboardings(query, status, companyId, ownerId, pageable)
                .map(this::populateNamesAndToDto);
    }

    @Override
    @Transactional
    public CompanyOnboardingDto updateOnboardingStatus(String onboardingId, UpdateOnboardingStatusRequest request, UserPrincipal principal) {
        CompanyOnboardingEntity entity = onboardingRepository.findByOnboardingId(onboardingId)
                .orElseThrow(() -> new IllegalArgumentException("Onboarding not found: " + onboardingId));

        String current = entity.getStatus();
        String target = request.getStatus().toUpperCase();

        validateOnboardingTransition(current, target);

        if ("COMPLETED".equals(target)) {
            // Check required milestones completion
            long totalRequired = milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrue(onboardingId);
            long completedRequired = milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrueAndStatus(onboardingId, "COMPLETED")
                    + milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrueAndStatus(onboardingId, "SKIPPED");

            if (completedRequired < totalRequired) {
                throw new IllegalStateException("Cannot complete onboarding while required milestones remain incomplete (" +
                        completedRequired + "/" + totalRequired + " completed)");
            }

            // Check unresolved blockers
            var openBlockers = blockerRepository.findByOnboardingIdAndStatusIn(onboardingId, List.of("OPEN", "IN_PROGRESS"));
            if (!openBlockers.isEmpty()) {
                throw new IllegalStateException("Cannot complete onboarding with " + openBlockers.size() + " unresolved blockers");
            }

            entity.setCompletedAt(LocalDateTime.now());
            entity.setProgressPercentage(100);
        } else if ("CANCELLED".equals(target)) {
            entity.setCancellationReason(request.getReason() != null ? request.getReason() : "Cancelled by user");
        }

        entity.setStatus(target);
        entity.setUpdatedAt(LocalDateTime.now());
        CompanyOnboardingEntity saved = onboardingRepository.save(entity);
        log.info("Transitioned onboarding {} status from {} to {}", onboardingId, current, target);
        return populateNamesAndToDto(saved);
    }

    @Override
    @Transactional
    public CompanyOnboardingDto assignOnboardingOwner(String onboardingId, AssignOnboardingOwnerRequest request, UserPrincipal principal) {
        CompanyOnboardingEntity entity = onboardingRepository.findByOnboardingId(onboardingId)
                .orElseThrow(() -> new IllegalArgumentException("Onboarding not found: " + onboardingId));

        String ownerName = request.getNewOwnerName();
        if (ownerName == null || ownerName.isBlank()) {
            ownerName = userRepository.findById(request.getNewOwnerId())
                    .map(u -> (u.getFirstName() != null ? u.getFirstName() + " " : "") + (u.getLastName() != null ? u.getLastName() : ""))
                    .filter(s -> !s.isBlank())
                    .orElse("User #" + request.getNewOwnerId());
        }

        entity.setAssignedOwnerId(request.getNewOwnerId());
        entity.setAssignedOwnerName(ownerName);
        entity.setUpdatedAt(LocalDateTime.now());

        CompanyOnboardingEntity saved = onboardingRepository.save(entity);
        log.info("Assigned onboarding {} owner to {} ({})", onboardingId, request.getNewOwnerId(), ownerName);
        return populateNamesAndToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyOnboardingMilestoneDto> getMilestones(String onboardingId) {
        return milestoneRepository.findByOnboarding_OnboardingIdOrderByDisplayOrderAsc(onboardingId).stream()
                .map(this::toMilestoneDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CompanyOnboardingMilestoneDto updateMilestoneStatus(String milestoneId, UpdateMilestoneStatusRequest request, UserPrincipal principal) {
        CompanyOnboardingMilestoneEntity entity = milestoneRepository.findByMilestoneId(milestoneId)
                .orElseThrow(() -> new IllegalArgumentException("Milestone not found: " + milestoneId));

        String target = request.getStatus().toUpperCase();

        if ("SKIPPED".equals(target) && Boolean.TRUE.equals(entity.getRequiredFlag())) {
            if (request.getExceptionReason() == null || request.getExceptionReason().isBlank()) {
                throw new IllegalStateException("Required milestones cannot be skipped without an authorized exceptionReason.");
            }
            entity.setExceptionReason(request.getExceptionReason());
        }

        if ("COMPLETED".equals(target)) {
            if (entity.getCompletedAt() == null) {
                entity.setCompletedAt(LocalDateTime.now());
            }
            if (request.getCompletionNotes() != null) {
                entity.setCompletionNotes(request.getCompletionNotes());
            }
        }

        if ("BLOCKED".equals(target)) {
            if (request.getBlockerDetails() != null) {
                entity.setBlockerDetails(request.getBlockerDetails());
            }
        }

        if ("IN_PROGRESS".equals(target) && entity.getStartedAt() == null) {
            entity.setStartedAt(LocalDateTime.now());
        }

        entity.setStatus(target);
        entity.setUpdatedAt(LocalDateTime.now());
        CompanyOnboardingMilestoneEntity saved = milestoneRepository.save(entity);

        // Recalculate parent onboarding progress
        String onboardingId = entity.getOnboarding().getOnboardingId();
        calculateProgress(onboardingId);

        log.info("Updated milestone {} status to {}", milestoneId, target);
        return toMilestoneDto(saved);
    }

    @Override
    @Transactional
    public int calculateProgress(String onboardingId) {
        CompanyOnboardingEntity entity = onboardingRepository.findByOnboardingId(onboardingId)
                .orElseThrow(() -> new IllegalArgumentException("Onboarding not found: " + onboardingId));

        long totalRequired = milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrue(onboardingId);
        long completedRequired = milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrueAndStatus(onboardingId, "COMPLETED")
                + milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrueAndStatus(onboardingId, "SKIPPED");

        int progress = 0;
        if (totalRequired > 0) {
            progress = (int) Math.round(((double) completedRequired / (double) totalRequired) * 100.0);
        } else {
            progress = 100;
        }

        entity.setProgressPercentage(progress);
        entity.setUpdatedAt(LocalDateTime.now());
        onboardingRepository.save(entity);
        return progress;
    }

    private void validateOnboardingTransition(String current, String target) {
        if (current.equals(target)) return;
        boolean valid = switch (current) {
            case "NOT_STARTED" -> "IN_PROGRESS".equals(target) || "CANCELLED".equals(target);
            case "IN_PROGRESS" -> "BLOCKED".equals(target) || "COMPLETED".equals(target) || "CANCELLED".equals(target);
            case "BLOCKED" -> "IN_PROGRESS".equals(target) || "CANCELLED".equals(target);
            case "COMPLETED" -> false; // Reopening requires explicit dedicated admin operation
            case "CANCELLED" -> false; // Terminal
            default -> false;
        };
        if (!valid) {
            throw new IllegalStateException("Invalid onboarding lifecycle transition from " + current + " to " + target);
        }
    }

    private CompanyOnboardingDto populateNamesAndToDto(CompanyOnboardingEntity entity) {
        String companyName = companyRepository.findById(entity.getCompanyId())
                .map(Company::getName)
                .orElse("Company #" + entity.getCompanyId());
        String templateName = templateService.getTemplate(entity.getTemplateId()).getName();
        return toDto(entity, companyName, templateName);
    }

    private CompanyOnboardingDto toDto(CompanyOnboardingEntity entity, String companyName, String templateName) {
        List<CompanyOnboardingMilestoneEntity> milestones = entity.getMilestones() != null && !entity.getMilestones().isEmpty()
                ? entity.getMilestones()
                : milestoneRepository.findByOnboarding_OnboardingIdOrderByDisplayOrderAsc(entity.getOnboardingId());

        int totalRequired = (int) milestones.stream().filter(m -> Boolean.TRUE.equals(m.getRequiredFlag())).count();
        int completedRequired = (int) milestones.stream()
                .filter(m -> Boolean.TRUE.equals(m.getRequiredFlag()) && ("COMPLETED".equals(m.getStatus()) || "SKIPPED".equals(m.getStatus())))
                .count();
        int blockedCount = (int) milestones.stream().filter(m -> "BLOCKED".equals(m.getStatus())).count();

        List<CompanyOnboardingMilestoneDto> milestoneDtos = milestones.stream()
                .map(this::toMilestoneDto)
                .collect(Collectors.toList());

        return CompanyOnboardingDto.builder()
                .onboardingId(entity.getOnboardingId())
                .companyId(entity.getCompanyId())
                .companyName(companyName)
                .relationshipId(entity.getRelationshipId())
                .templateId(entity.getTemplateId())
                .templateName(templateName)
                .templateVersion(entity.getTemplateVersion())
                .status(entity.getStatus())
                .assignedOwnerId(entity.getAssignedOwnerId())
                .assignedOwnerName(entity.getAssignedOwnerName())
                .startDate(entity.getStartDate())
                .targetCompletionDate(entity.getTargetCompletionDate())
                .completedAt(entity.getCompletedAt())
                .progressPercentage(entity.getProgressPercentage())
                .requiredMilestonesTotal(totalRequired)
                .requiredMilestonesCompleted(completedRequired)
                .blockedMilestonesCount(blockedCount)
                .blockerSummary(entity.getBlockerSummary())
                .cancellationReason(entity.getCancellationReason())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .milestones(milestoneDtos)
                .build();
    }

    private CompanyOnboardingMilestoneDto toMilestoneDto(CompanyOnboardingMilestoneEntity entity) {
        boolean isOverdue = !"COMPLETED".equals(entity.getStatus())
                && !"SKIPPED".equals(entity.getStatus())
                && entity.getTargetDate() != null
                && entity.getTargetDate().isBefore(LocalDateTime.now());

        return CompanyOnboardingMilestoneDto.builder()
                .milestoneId(entity.getMilestoneId())
                .onboardingId(entity.getOnboarding() != null ? entity.getOnboarding().getOnboardingId() : null)
                .templateMilestoneId(entity.getTemplateMilestoneId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .displayOrder(entity.getDisplayOrder())
                .requiredFlag(entity.getRequiredFlag())
                .status(entity.getStatus())
                .assignedOwnerId(entity.getAssignedOwnerId())
                .assignedOwnerName(entity.getAssignedOwnerName())
                .targetDate(entity.getTargetDate())
                .isOverdue(isOverdue)
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .completionNotes(entity.getCompletionNotes())
                .blockerDetails(entity.getBlockerDetails())
                .exceptionReason(entity.getExceptionReason())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}


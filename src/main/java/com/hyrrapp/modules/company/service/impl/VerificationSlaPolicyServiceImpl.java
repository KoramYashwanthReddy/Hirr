package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.VerificationSlaPolicyDto;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationSlaDurationType;
import com.hyrrapp.modules.company.entity.VerificationSlaPolicy;
import com.hyrrapp.modules.company.repository.VerificationSlaPolicyRepository;
import com.hyrrapp.modules.company.service.VerificationSlaPolicyService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationSlaPolicyServiceImpl implements VerificationSlaPolicyService {

    private final VerificationSlaPolicyRepository policyRepository;

    @PostConstruct
    public void init() {
        try {
            ensureDefaultPoliciesInitialized();
        } catch (Exception e) {
            log.warn("Could not auto-seed SLA policies on startup (may be waiting for migrations): {}", e.getMessage());
        }
    }

    @Override
    @Transactional
    public void ensureDefaultPoliciesInitialized() {
        if (policyRepository.count() == 0) {
            log.info("Bootstrapping default Company Verification SLA policies...");

            policyRepository.save(VerificationSlaPolicy.builder()
                    .policyKey("STANDARD_DEFAULT")
                    .name("Standard Verification (48h)")
                    .description("Default SLA policy for standard company verification applications")
                    .targetPriority("DEFAULT")
                    .targetDurationHours(48)
                    .durationType(VerificationSlaDurationType.CALENDAR_HOURS)
                    .reminderThresholdHours(12)
                    .escalationThresholdHours(0)
                    .escalationAction("NOTIFY_REVIEWER_AND_LEAD")
                    .active(true)
                    .build());

            policyRepository.save(VerificationSlaPolicy.builder()
                    .policyKey("URGENT_PRIORITY")
                    .name("Urgent Verification (24h)")
                    .description("Fast-track SLA for urgent priority company verification cases")
                    .targetPriority("URGENT")
                    .targetDurationHours(24)
                    .durationType(VerificationSlaDurationType.CALENDAR_HOURS)
                    .reminderThresholdHours(6)
                    .escalationThresholdHours(0)
                    .escalationAction("NOTIFY_AND_REASSIGN_LEAD")
                    .active(true)
                    .build());

            policyRepository.save(VerificationSlaPolicy.builder()
                    .policyKey("HIGH_PRIORITY")
                    .name("High Priority Verification (36h)")
                    .description("Accelerated SLA for high priority company verification cases")
                    .targetPriority("HIGH")
                    .targetDurationHours(36)
                    .durationType(VerificationSlaDurationType.CALENDAR_HOURS)
                    .reminderThresholdHours(8)
                    .escalationThresholdHours(0)
                    .escalationAction("NOTIFY_REVIEWER_AND_LEAD")
                    .active(true)
                    .build());

            policyRepository.save(VerificationSlaPolicy.builder()
                    .policyKey("LOW_PRIORITY")
                    .name("Low Priority Verification (72h)")
                    .description("Extended SLA policy for low priority verification reviews")
                    .targetPriority("LOW")
                    .targetDurationHours(72)
                    .durationType(VerificationSlaDurationType.CALENDAR_HOURS)
                    .reminderThresholdHours(18)
                    .escalationThresholdHours(0)
                    .escalationAction("NOTIFY_REVIEWER")
                    .active(true)
                    .build());

            policyRepository.save(VerificationSlaPolicy.builder()
                    .policyKey("BUSINESS_HOURS_STANDARD")
                    .name("Business Hours Standard (3 Days)")
                    .description("Mon-Fri 9AM-6PM working hours SLA policy spanning 3 business days (27h)")
                    .targetPriority("BUSINESS")
                    .targetDurationHours(27)
                    .durationType(VerificationSlaDurationType.BUSINESS_HOURS)
                    .businessHoursStart(9)
                    .businessHoursEnd(18)
                    .reminderThresholdHours(9)
                    .escalationThresholdHours(0)
                    .escalationAction("NOTIFY_REVIEWER_AND_LEAD")
                    .active(true)
                    .build());

            log.info("Default SLA policies seeded successfully: 5 policies configured.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationSlaPolicyDto> getAllPolicies() {
        return policyRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationSlaPolicy getPolicyByKey(String key) {
        return policyRepository.findByPolicyKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("SLA policy not found with key: " + key));
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationSlaPolicy resolvePolicyForCase(CompanyVerificationCase vCase) {
        String priority = vCase != null && vCase.getPriority() != null ? vCase.getPriority().toUpperCase() : "DEFAULT";
        return policyRepository.findByTargetPriorityAndActiveTrue(priority)
                .or(() -> policyRepository.findByPolicyKey("STANDARD_DEFAULT"))
                .or(() -> policyRepository.findAll().stream().findFirst())
                .orElseThrow(() -> new ResourceNotFoundException("No active SLA policy available"));
    }

    @Override
    @Transactional
    public VerificationSlaPolicyDto savePolicy(VerificationSlaPolicyDto dto, User actor) {
        if (dto.getTargetDurationHours() <= 0) {
            throw new BadRequestException("Target duration hours must be greater than zero");
        }
        if (dto.getReminderThresholdHours() < 0) {
            throw new BadRequestException("Reminder threshold hours cannot be negative");
        }

        VerificationSlaPolicy policy = policyRepository.findByPolicyKey(dto.getPolicyKey())
                .orElseGet(() -> VerificationSlaPolicy.builder().policyKey(dto.getPolicyKey()).build());

        policy.setName(dto.getName());
        policy.setDescription(dto.getDescription());
        policy.setTargetPriority(dto.getTargetPriority() != null ? dto.getTargetPriority().toUpperCase() : "DEFAULT");
        policy.setTargetDurationHours(dto.getTargetDurationHours());
        policy.setDurationType(dto.getDurationType() != null ? dto.getDurationType() : VerificationSlaDurationType.CALENDAR_HOURS);
        policy.setReminderThresholdHours(dto.getReminderThresholdHours());
        policy.setEscalationThresholdHours(dto.getEscalationThresholdHours());
        policy.setEscalationAction(dto.getEscalationAction() != null ? dto.getEscalationAction() : "NOTIFY_REVIEWER_AND_LEAD");
        policy.setBusinessHoursStart(dto.getBusinessHoursStart() > 0 ? dto.getBusinessHoursStart() : 9);
        policy.setBusinessHoursEnd(dto.getBusinessHoursEnd() > 0 ? dto.getBusinessHoursEnd() : 18);
        policy.setActive(dto.isActive());

        VerificationSlaPolicy saved = policyRepository.save(policy);
        return toDto(saved);
    }

    private VerificationSlaPolicyDto toDto(VerificationSlaPolicy p) {
        return VerificationSlaPolicyDto.builder()
                .id(p.getId())
                .policyKey(p.getPolicyKey())
                .name(p.getName())
                .description(p.getDescription())
                .targetPriority(p.getTargetPriority())
                .targetDurationHours(p.getTargetDurationHours())
                .durationType(p.getDurationType())
                .reminderThresholdHours(p.getReminderThresholdHours())
                .escalationThresholdHours(p.getEscalationThresholdHours())
                .escalationAction(p.getEscalationAction())
                .businessHoursStart(p.getBusinessHoursStart())
                .businessHoursEnd(p.getBusinessHoursEnd())
                .active(p.isActive())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }
}

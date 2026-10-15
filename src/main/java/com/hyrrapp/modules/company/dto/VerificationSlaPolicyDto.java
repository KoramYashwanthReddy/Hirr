package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationSlaDurationType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationSlaPolicyDto {
    private Long id;

    @NotBlank(message = "Policy key is required")
    private String policyKey;

    @NotBlank(message = "Policy name is required")
    private String name;

    private String description;

    @NotBlank(message = "Target priority is required")
    private String targetPriority;

    @Min(value = 1, message = "Target duration must be at least 1 hour")
    private int targetDurationHours;

    @NotNull(message = "Duration type is required")
    private VerificationSlaDurationType durationType;

    @Min(value = 0, message = "Reminder threshold cannot be negative")
    private int reminderThresholdHours;

    @Min(value = 0, message = "Escalation threshold cannot be negative")
    private int escalationThresholdHours;

    private String escalationAction;

    @Min(0)
    private int businessHoursStart;

    @Min(1)
    private int businessHoursEnd;

    private boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

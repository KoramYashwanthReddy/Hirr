package com.hyrrapp.modules.user.dto.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeletionRequestDto {
    private Long id;
    private String status;
    private String reason;
    private String blockerReason;
    private boolean blocked;
    private LocalDateTime gracePeriodEndsAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private String instructions;
}

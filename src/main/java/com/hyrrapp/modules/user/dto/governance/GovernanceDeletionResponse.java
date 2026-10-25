package com.hyrrapp.modules.user.dto.governance;

import com.hyrrapp.modules.user.entity.DeletionRequestStatus;
import com.hyrrapp.modules.user.entity.UserDeletionRequest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceDeletionResponse {
    private Long id;
    private Long userId;
    private String userEmail;
    private String userName;
    private DeletionRequestStatus status;
    private String reason;
    private String blockerReason;
    private LocalDateTime gracePeriodEndsAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;

    public static GovernanceDeletionResponse fromEntity(UserDeletionRequest req) {
        if (req == null) return null;
        return GovernanceDeletionResponse.builder()
                .id(req.getId())
                .userId(req.getUser() != null ? req.getUser().getId() : null)
                .userEmail(req.getUser() != null ? req.getUser().getEmail() : null)
                .userName(req.getUser() != null ? req.getUser().getName() : "User")
                .status(req.getStatus())
                .reason(req.getReason())
                .blockerReason(req.getBlockerReason())
                .gracePeriodEndsAt(req.getGracePeriodEndsAt())
                .confirmedAt(req.getConfirmedAt())
                .completedAt(req.getCompletedAt())
                .createdAt(req.getCreatedAt())
                .build();
    }
}

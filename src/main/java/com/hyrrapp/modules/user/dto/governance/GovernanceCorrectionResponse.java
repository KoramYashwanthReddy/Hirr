package com.hyrrapp.modules.user.dto.governance;

import com.hyrrapp.modules.user.entity.CorrectionRequestStatus;
import com.hyrrapp.modules.user.entity.UserCorrectionRequest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceCorrectionResponse {
    private Long id;
    private Long userId;
    private String userEmail;
    private String userName;
    private String fieldName;
    private String currentValue;
    private String requestedValue;
    private String reason;
    private CorrectionRequestStatus status;
    private String reviewNotes;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;

    public static GovernanceCorrectionResponse fromEntity(UserCorrectionRequest req) {
        if (req == null) return null;
        return GovernanceCorrectionResponse.builder()
                .id(req.getId())
                .userId(req.getUser() != null ? req.getUser().getId() : null)
                .userEmail(req.getUser() != null ? req.getUser().getEmail() : null)
                .userName(req.getUser() != null ? req.getUser().getName() : "User")
                .fieldName(req.getFieldName())
                .currentValue(req.getCurrentValue())
                .requestedValue(req.getRequestedValue())
                .reason(req.getReason())
                .status(req.getStatus())
                .reviewNotes(req.getReviewNotes())
                .createdAt(req.getCreatedAt())
                .reviewedAt(req.getReviewedAt())
                .build();
    }
}

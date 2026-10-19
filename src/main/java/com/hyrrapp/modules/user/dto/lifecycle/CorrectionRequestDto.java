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
public class CorrectionRequestDto {
    private Long id;
    private String fieldName;
    private String currentValue;
    private String requestedValue;
    private String reason;
    private String status;
    private String reviewNotes;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
}

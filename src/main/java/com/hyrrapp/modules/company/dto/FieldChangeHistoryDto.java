package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldChangeHistoryDto {

    private Long id;
    private Long caseId;
    private String fieldName;
    private String previousValue;
    private String newValue;
    private String actorEmail;
    private String reason;
    private LocalDateTime timestamp;
}

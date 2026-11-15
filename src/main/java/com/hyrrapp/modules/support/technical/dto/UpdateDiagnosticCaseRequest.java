package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateDiagnosticCaseRequest {

    private String title;

    private String description;

    private String category;

    private String severity;

    private String priority;

    private String status;

    private String environment;

    private String affectedFeature;

    private String reproductionStatus;

    private LocalDateTime dueAt;
}


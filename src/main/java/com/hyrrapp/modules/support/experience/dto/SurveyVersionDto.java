package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurveyVersionDto {
    private String versionId;
    private String surveyId;
    private Integer versionNumber;
    private String status;
    private String surveySnapshotJson;
    private Long publishedById;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
}


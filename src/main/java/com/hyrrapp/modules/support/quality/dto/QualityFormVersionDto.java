package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityFormVersionDto {
    private String versionId;
    private String formId;
    private Integer versionNumber;
    private String status;
    private String formSnapshotJson;
    private Long publishedById;
    private LocalDateTime publishedAt;
    private LocalDateTime retiredAt;
}


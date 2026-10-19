package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportExportResponseDto {

    private String exportId;
    private String reportType;
    private String format;
    private String status;
    private int recordCount;
    private String fileName;
    private String downloadUrl;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
}

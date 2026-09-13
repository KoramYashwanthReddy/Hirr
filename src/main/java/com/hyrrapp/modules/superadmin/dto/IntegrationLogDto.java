package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationLogDto {
    private Long id;
    private String integrationKey;
    private String eventTitle;
    private String detail;
    private String status;
    private String dotColor;
    private String timestampStr;
    private LocalDateTime createdAt;
}

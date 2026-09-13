package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyActivityResponse {
    private Long id;
    private String title;
    private String actor;
    private String timestamp;
    private String category;
    private String ipAddress;
    private String logId;
    private String dotColor;
}

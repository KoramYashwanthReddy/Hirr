package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecentApiActivityDto {
    private String timestamp;
    private String endpoint;
    private int statusCode;
    private String latency;
    private String result;
}

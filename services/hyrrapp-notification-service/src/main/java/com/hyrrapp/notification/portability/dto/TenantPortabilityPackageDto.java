package com.hyrrapp.notification.portability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantPortabilityPackageDto {

    @Builder.Default
    private String formatVersion = "1.0";

    @Builder.Default
    private LocalDateTime exportedAt = LocalDateTime.now();

    private Long tenantId;

    @Builder.Default
    private Map<String, Object> configuration = new HashMap<>();

    @Builder.Default
    private List<Map<String, Object>> automationRules = new ArrayList<>();

    @Builder.Default
    private int totalRecords = 0;

    private String checksum;
}


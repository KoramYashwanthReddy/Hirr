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
public class UserPortabilityPackageDto {

    @Builder.Default
    private String formatVersion = "1.0";

    @Builder.Default
    private LocalDateTime exportedAt = LocalDateTime.now();

    private Long userId;
    private String userEmail;

    @Builder.Default
    private Map<String, Object> preferences = new HashMap<>();

    @Builder.Default
    private List<Map<String, Object>> notifications = new ArrayList<>();

    @Builder.Default
    private List<Map<String, Object>> feedback = new ArrayList<>();

    @Builder.Default
    private List<Map<String, Object>> activePushSubscriptions = new ArrayList<>();

    @Builder.Default
    private int totalRecords = 0;

    private String checksum;
}


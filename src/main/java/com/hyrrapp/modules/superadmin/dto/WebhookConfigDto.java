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
public class WebhookConfigDto {
    private Long id;
    private String name;
    private String url;
    private String events;
    private String secretToken;
    private Boolean active;
    private LocalDateTime lastTriggered;
    private String lastStatus;
}

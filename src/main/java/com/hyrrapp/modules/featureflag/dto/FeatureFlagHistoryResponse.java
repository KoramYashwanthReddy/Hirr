package com.hyrrapp.modules.featureflag.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeatureFlagHistoryResponse {

    private Long id;
    private String action;
    private String actorEmail;
    private Long actorId;
    private String details;
    private String ipAddress;
    private LocalDateTime timestamp;
}

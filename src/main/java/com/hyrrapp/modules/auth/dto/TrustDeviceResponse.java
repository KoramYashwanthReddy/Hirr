package com.hyrrapp.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustDeviceResponse {
    private String deviceId;
    private boolean isTrusted;
    private String trustChoice;
    private String message;
    private LocalDateTime expiresAt;
}

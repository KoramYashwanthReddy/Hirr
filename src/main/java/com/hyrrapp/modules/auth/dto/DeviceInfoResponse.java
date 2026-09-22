package com.hyrrapp.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceInfoResponse {
    private String deviceId;
    private String browser;
    private String os;
    private String ipAddress;
    private String location;
    private String userAgent;
    private boolean isCurrentlyTrusted;
    private String trustStatus; // "TRUSTED", "UNTRUSTED", "PENDING_VERIFICATION"
}

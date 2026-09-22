package com.hyrrapp.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustDeviceRequest {
    private String deviceId;
    private String deviceName;
    private String trustChoice; // "TRUST" or "DONT_TRUST"
    private int rememberDays;   // default 30
}

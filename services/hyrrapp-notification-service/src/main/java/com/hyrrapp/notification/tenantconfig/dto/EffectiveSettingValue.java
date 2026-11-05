package com.hyrrapp.notification.tenantconfig.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EffectiveSettingValue {
    private Object value;
    private EffectiveSettingSource source;
    private boolean overridden;
    private String explanation;
}


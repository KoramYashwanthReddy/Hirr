package com.hyrrapp.modules.preference.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PreferenceDecision {
    private boolean allowed;
    private String reason;

    public static PreferenceDecision allow() {
        return PreferenceDecision.builder().allowed(true).reason("ALLOWED").build();
    }

    public static PreferenceDecision deny(String reason) {
        return PreferenceDecision.builder().allowed(false).reason(reason).build();
    }
}

package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModerationSettingsDto {
    private Boolean autoFlagSpam;
    private Boolean toxicityAiScan;
    private Integer autoSuspendThreshold;
    private Integer flagThreshold;
    private String notifyAdminEmail;
}

package com.hyrrapp.modules.support.omnichannel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelPreferenceDto {
    private String preferenceId;
    private Long userId;
    private String userEmail;
    private String companyId;
    private boolean inAppEnabled;
    private boolean emailEnabled;
    private boolean liveChatEnabled;
    private boolean smsEnabled;
    private boolean whatsappEnabled;
    private boolean promotionalOptIn;
    private String preferredChannel;
    private String consentEvidenceRef;
    private Instant consentUpdatedAt;
}


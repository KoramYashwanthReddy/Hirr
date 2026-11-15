package com.hyrrapp.modules.support.omnichannel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateOmnichannelPreferenceRequest {
    private Long targetUserId;
    private String targetUserEmail;
    private Boolean inAppEnabled;
    private Boolean emailEnabled;
    private Boolean liveChatEnabled;
    private Boolean smsEnabled;
    private Boolean whatsappEnabled;
    private Boolean promotionalOptIn;
    private String preferredChannel;
    private String consentEvidenceRef;
}


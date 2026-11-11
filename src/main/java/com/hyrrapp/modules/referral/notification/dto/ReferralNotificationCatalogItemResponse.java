package com.hyrrapp.modules.referral.notification.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.notification.entity.NotificationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReferralNotificationCatalogItemResponse {

    private String name;
    private NotificationType notificationType;
    private EmailType emailType;
    private String category;
    private String privacyTier;
    private boolean emailPermitted;
    private String defaultTitle;
    private String description;
}


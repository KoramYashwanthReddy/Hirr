package com.hyrrapp.notification.dto;

import com.hyrrapp.notification.entity.NotificationEvent;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDispatchRequest {

    @NotBlank
    @Email
    private String recipientEmail;

    private Long userId;
    private Long tenantId;

    @NotBlank
    private String title;

    @NotBlank
    private String message;

    @Builder.Default
    private NotificationEvent.Channel channel = NotificationEvent.Channel.IN_APP;
}

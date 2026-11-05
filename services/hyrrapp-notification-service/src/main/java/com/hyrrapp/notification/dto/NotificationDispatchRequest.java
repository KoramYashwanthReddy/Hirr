package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hyrrapp.notification.entity.NotificationEvent;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class NotificationDispatchRequest {

    @NotBlank
    @Email
    @Size(max = 255)
    private String recipientEmail;

    private Long userId;
    private Long tenantId;

    @NotBlank
    @Size(max = 255)
    private String title;

    @NotBlank
    @Size(max = 4000)
    private String message;

    @Builder.Default
    private NotificationEvent.Channel channel = NotificationEvent.Channel.IN_APP;
}

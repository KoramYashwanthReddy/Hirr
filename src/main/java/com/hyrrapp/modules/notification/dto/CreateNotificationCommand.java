package com.hyrrapp.modules.notification.dto;

import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class CreateNotificationCommand {

    @NotNull(message = "userId is required")
    private Long userId;

    @NotNull(message = "type is required")
    private NotificationType type;

    @NotBlank(message = "title is required")
    @Size(max = 200, message = "title must not exceed 200 characters")
    private String title;

    @NotBlank(message = "message is required")
    @Size(max = 2000, message = "message must not exceed 2000 characters")
    private String message;

    private RelatedResourceType relatedResourceType;

    private Long relatedResourceId;

    /**
     * Stable key supplied by the authoritative domain operation.  When set,
     * repeated delivery of the same committed event is a no-op.
     */
    @Size(max = 255, message = "idempotencyKey must not exceed 255 characters")
    private String idempotencyKey;
}

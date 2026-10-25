package com.hyrrapp.messaging.dto;

import com.hyrrapp.messaging.domain.ParticipantRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationParticipantDto {
    private Long id;
    private Long userId;
    private String userType;
    private ParticipantRole role;
    private LocalDateTime joinedAt;
    private LocalDateTime lastReadAt;
    private Long unreadCount;
    private boolean isMuted;
    private boolean isArchived;
}

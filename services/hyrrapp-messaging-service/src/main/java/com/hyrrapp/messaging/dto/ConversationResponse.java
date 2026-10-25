package com.hyrrapp.messaging.dto;

import com.hyrrapp.messaging.domain.ConversationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationResponse {
    private Long id;
    private ConversationType type;
    private String title;
    private Long creatorId;
    private Long companyId;
    private LocalDateTime lastMessageAt;
    private String lastMessagePreview;
    private Long unreadCount;
    private boolean isMuted;
    private boolean isArchived;
    private List<ConversationParticipantDto> participants;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.hyrrapp.modules.company.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversationParticipantResponse {

    private Long userId;
    private String displayName;
    private String role;
    private String email;
    private boolean isAssignedReviewer;
    private boolean active;
}

package com.hyrrapp.modules.support.notes.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalNoteDto {
    private Long id;
    private String noteId;
    private String ticketReference;
    private Long authorUserId;
    private String authorName;
    private String authorEmail;
    private String authorRole;
    private String content;
    private String noteType; // 'NOTE' or 'DISCUSSION_REPLY'
    private Long parentNoteId;
    private String visibility; // 'INTERNAL_ONLY'
    private String companyId;
    private boolean isEdited;
    
    @Builder.Default
    private List<InternalNoteDto> replies = new ArrayList<>();
    
    private int replyCount;
    private Instant createdAt;
    private Instant updatedAt;
    private long version;
}


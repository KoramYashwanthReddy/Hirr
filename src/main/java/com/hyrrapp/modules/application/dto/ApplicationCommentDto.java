package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.enums.CommentVisibility;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationCommentDto {
    private Long id;
    private Long applicationId;
    private Long companyId;
    private Long authorUserId;
    private String authorName;
    private String authorRole;
    private String commentText;
    private CommentVisibility visibility;
    private Boolean isEdited;
    private LocalDateTime editedAt;
    private LocalDateTime createdAt;
}


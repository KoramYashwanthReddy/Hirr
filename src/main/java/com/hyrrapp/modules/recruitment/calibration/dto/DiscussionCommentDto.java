package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiscussionCommentDto {

    private Long id;
    private Long topicId;
    private Long authorUserId;
    private String authorName;
    private String commentText;
    private String agreementFlag;
    private LocalDateTime createdAt;
}

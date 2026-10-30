package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiscussionTopicDto {

    private Long id;
    private Long workspaceId;
    private Long criterionId;
    private String criterionName;
    private String topicType;
    private String title;
    private String description;
    private String status;
    private String resolutionRationale;
    private Long resolvedByUserId;
    private String resolvedByName;
    private LocalDateTime resolvedAt;
    private Long createdByUserId;
    private String createdByName;
    private LocalDateTime createdAt;
    private int commentsCount;
    private List<DiscussionCommentDto> comments;
}

package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.interviewprep.entity.PrepChecklistCategory;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrepChecklistItemDto {
    private Long id;
    private Long planId;
    private String title;
    private String description;
    private PrepChecklistCategory category;
    private boolean completed;
    private Instant dueDate;
    private int displayOrder;
    private Instant completedAt;
    private Instant createdAt;
    private Instant updatedAt;
}


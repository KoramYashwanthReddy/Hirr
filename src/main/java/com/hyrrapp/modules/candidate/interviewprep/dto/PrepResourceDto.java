package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.interviewprep.entity.PrepResourceCategory;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepResourceType;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrepResourceDto {
    private Long id;
    private String title;
    private String description;
    private PrepResourceCategory category;
    private PrepResourceType resourceType;
    private String contentOrUrl;
    private Integer estimatedReadTimeMinutes;
    private boolean isFeatured;
    private boolean isBookmarked;
    private Instant createdAt;
}


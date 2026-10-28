package com.hyrrapp.modules.jobs.dto;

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
public class JobCollectionDto {
    private Long id;
    private Long userId;
    private String name;
    private String description;
    private String color;
    private long itemCount;
    private List<JobStarredItemDto> jobs;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

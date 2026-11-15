package com.hyrrapp.modules.support.manager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ManagerSavedViewDto {
    private String viewId;
    private Long managerUserId;
    private String viewName;
    private String departmentFilter;
    private String queueFilter;
    private String priorityFilter;
    private boolean isDefault;
    private LocalDateTime createdAt;
}


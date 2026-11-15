package com.hyrrapp.modules.support.manager.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateManagerSavedViewRequest {

    @NotBlank(message = "viewName cannot be blank")
    private String viewName;

    private String departmentFilter;
    private String queueFilter;
    private String priorityFilter;
    private Boolean isDefault;
}


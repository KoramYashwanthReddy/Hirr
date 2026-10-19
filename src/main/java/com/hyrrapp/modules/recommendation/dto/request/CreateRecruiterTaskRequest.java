package com.hyrrapp.modules.recommendation.dto.request;

import com.hyrrapp.modules.recommendation.enums.HiringActionCategory;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRecruiterTaskRequest {

    @NotBlank(message = "Task title is required")
    private String title;

    private String candidateName;
    private Long jobId;
    private Long applicationId;
    private HiringActionPriority priority;
    private HiringActionCategory category;
    private LocalDate dueDate;
    private String notes;
}

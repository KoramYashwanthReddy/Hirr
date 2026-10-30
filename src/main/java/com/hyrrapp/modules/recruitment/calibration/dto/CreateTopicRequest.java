package com.hyrrapp.modules.recruitment.calibration.dto;

import com.hyrrapp.modules.recruitment.calibration.enums.DiscussionTopicType;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTopicRequest {

    @NotBlank(message = "Topic title is required")
    private String title;

    private String description;

    private DiscussionTopicType topicType;

    private Long criterionId;

    private String criterionName;
}

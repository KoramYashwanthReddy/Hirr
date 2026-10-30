package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.enums.CommentVisibility;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateApplicationCommentRequest {

    @NotBlank(message = "Comment text is required")
    private String commentText;

    private CommentVisibility visibility;
}


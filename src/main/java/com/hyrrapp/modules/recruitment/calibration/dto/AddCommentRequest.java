package com.hyrrapp.modules.recruitment.calibration.dto;

import com.hyrrapp.modules.recruitment.calibration.enums.CommentAgreement;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddCommentRequest {

    @NotBlank(message = "Comment text is required")
    private String commentText;

    private CommentAgreement agreementFlag;
}

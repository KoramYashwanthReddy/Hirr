package com.hyrrapp.modules.jobs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminPosterDecisionRequest {

    @NotBlank(message = "Decision is required")
    @Pattern(regexp = "APPROVE|REJECT|SUSPEND|REINSTATE|REVOKE", message = "Decision must be APPROVE, REJECT, SUSPEND, REINSTATE, or REVOKE")
    private String decision;

    @Size(max = 2000, message = "Reason cannot exceed 2000 characters")
    private String reason;

    @Size(max = 2000, message = "Admin notes cannot exceed 2000 characters")
    private String adminNotes;

    /**
     * Optional validity in months (defaults to 12 months on approval)
     */
    private Integer validityMonths;
}

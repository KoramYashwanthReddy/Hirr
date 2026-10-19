package com.hyrrapp.modules.user.dto.lifecycle;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateDeletionRequest {
    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;

    private String confirmationPassword;
}

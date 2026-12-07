package com.hyrrapp.modules.billing.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancellationRequestDto {
    private boolean immediate;
    @Size(max = 500, message = "Cancellation reason must not exceed 500 characters")
    private String reason;

    @Size(max = 1000, message = "Cancellation feedback must not exceed 1000 characters")
    private String feedback;
    private Long companyId;

    @Size(max = 128, message = "Idempotency key must not exceed 128 characters")
    @Pattern(regexp = "^[A-Za-z0-9._:-]*$", message = "Idempotency key contains unsupported characters")
    private String idempotencyKey;

    public CancellationRequestDto(boolean immediate, String reason, String feedback) {
        this.immediate = immediate;
        this.reason = reason;
        this.feedback = feedback;
        this.companyId = null;
    }

    public CancellationRequestDto(boolean immediate, String reason, String feedback, Long companyId) {
        this.immediate = immediate;
        this.reason = reason;
        this.feedback = feedback;
        this.companyId = companyId;
    }
}

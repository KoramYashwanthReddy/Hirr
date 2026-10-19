package com.hyrrapp.modules.billing.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancellationRequestDto {
    private boolean immediate;
    private String reason;
    private String feedback;
    private Long companyId;

    public CancellationRequestDto(boolean immediate, String reason, String feedback) {
        this.immediate = immediate;
        this.reason = reason;
        this.feedback = feedback;
        this.companyId = null;
    }
}

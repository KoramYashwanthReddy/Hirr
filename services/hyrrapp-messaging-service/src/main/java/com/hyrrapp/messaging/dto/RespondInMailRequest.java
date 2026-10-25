package com.hyrrapp.messaging.dto;

import com.hyrrapp.messaging.domain.InMailStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RespondInMailRequest {

    @NotNull(message = "Response status is required (ACCEPTED or DECLINED)")
    private InMailStatus status;

    private String responseNote;
}

package com.hyrrapp.modules.recruitment.calibration.dto;

import com.hyrrapp.modules.recruitment.calibration.enums.ConsensusOutcome;
import com.hyrrapp.modules.recruitment.calibration.enums.ConsensusStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordConsensusRequest {

    @NotNull(message = "Consensus status is required")
    private ConsensusStatus consensusStatus;

    private ConsensusOutcome consensusOutcome;

    @NotBlank(message = "Consensus rationale is required")
    private String rationale;
}

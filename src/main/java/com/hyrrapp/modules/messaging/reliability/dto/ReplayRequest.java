package com.hyrrapp.modules.messaging.reliability.dto;

import com.hyrrapp.modules.messaging.reliability.enums.ReplayMode;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReplayRequest {

    @Builder.Default
    private ReplayMode mode = ReplayMode.SINGLE_EVENT;

    @NotBlank(message = "Operational justification is mandatory for message replay")
    private String reason;

    private List<String> targetDlqIds;

    @Builder.Default
    private boolean dryRun = false;

    @Builder.Default
    private int batchLimit = 50;
}


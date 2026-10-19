package com.hyrrapp.modules.recommendation.dto.response;

import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Response payload returned after triggering an authorized interest profile rebuild.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileRebuildResponseDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;

    private String status;

    private BehavioralIntent primaryIntent;

    private int dimensionsComputed;

    private LocalDateTime rebuiltAt;
}

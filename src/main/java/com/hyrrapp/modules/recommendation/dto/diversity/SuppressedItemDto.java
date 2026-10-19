package com.hyrrapp.modules.recommendation.dto.diversity;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.enums.SuppressionReason;
import lombok.*;

/**
 * Audit record of an item excluded, penalized, or suppressed during candidate selection.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SuppressedItemDto {

    private String id;
    private Long targetId;
    private SuppressionReason reason;
    private String explanation;
}

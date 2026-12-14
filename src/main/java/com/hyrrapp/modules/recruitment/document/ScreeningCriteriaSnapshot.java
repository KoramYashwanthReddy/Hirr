package com.hyrrapp.modules.recruitment.document;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ScreeningCriteriaSnapshot {
    private Long id;
    private Long jobId;
    private Long companyId;
    @Builder.Default private Integer version = 1;
    private String title;
    private String description;
    @Builder.Default private BigDecimal minimumPassingScore = BigDecimal.valueOf(70);
    @Builder.Default private Boolean isWeighted = true;
    @Builder.Default private Boolean isActive = true;
    @Builder.Default private List<ScreeningCriterionSnapshot> items = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

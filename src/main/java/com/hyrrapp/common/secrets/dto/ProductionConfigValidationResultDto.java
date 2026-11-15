package com.hyrrapp.common.secrets.dto;

import com.hyrrapp.common.secrets.entity.ProductionConfigAuditEntity;
import lombok.*;
import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductionConfigValidationResultDto {
    private Boolean overallCompliant;
    private Integer criticalCount;
    private Integer highCount;
    private Integer checkedCount;
    private Instant timestamp;
    private List<ProductionConfigAuditEntity> rules;
}


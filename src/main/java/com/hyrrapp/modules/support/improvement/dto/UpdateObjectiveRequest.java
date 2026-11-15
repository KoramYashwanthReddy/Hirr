package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateObjectiveRequest {
    private String title;
    private String description;
    private BigDecimal currentValue;
    private LocalDate dueDate;
    private String status;
    private String outcome;
}


package com.hyrrapp.modules.resumeintelligence.timeline.dto;

import com.hyrrapp.modules.resumeintelligence.timeline.enums.DatePrecision;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParsedTimelineDateDto {
    private String rawText;
    private LocalDate date;
    private DatePrecision precision;
    private boolean isCurrent;
    private boolean isAmbiguous;
    private String validationMessage;
}


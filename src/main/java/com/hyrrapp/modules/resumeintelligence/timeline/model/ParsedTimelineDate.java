package com.hyrrapp.modules.resumeintelligence.timeline.model;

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
public class ParsedTimelineDate {
    private String rawText;
    private LocalDate date;
    private DatePrecision precision;
    private boolean isCurrent;
    private boolean isAmbiguous;
    private String validationMessage;

    public static ParsedTimelineDate missing(String rawText) {
        return ParsedTimelineDate.builder()
                .rawText(rawText)
                .precision(DatePrecision.MISSING)
                .isCurrent(false)
                .isAmbiguous(false)
                .validationMessage("Date is missing or unstated")
                .build();
    }

    public static ParsedTimelineDate invalid(String rawText, String reason) {
        return ParsedTimelineDate.builder()
                .rawText(rawText)
                .precision(DatePrecision.INVALID)
                .isCurrent(false)
                .isAmbiguous(false)
                .validationMessage(reason)
                .build();
    }

    public static ParsedTimelineDate ambiguous(String rawText, LocalDate date, String reason) {
        return ParsedTimelineDate.builder()
                .rawText(rawText)
                .date(date)
                .precision(DatePrecision.AMBIGUOUS)
                .isCurrent(false)
                .isAmbiguous(true)
                .validationMessage(reason)
                .build();
    }

    public static ParsedTimelineDate present(LocalDate referenceDate, String rawText) {
        return ParsedTimelineDate.builder()
                .rawText(rawText != null ? rawText : "Present")
                .date(referenceDate)
                .precision(DatePrecision.PRESENT)
                .isCurrent(true)
                .isAmbiguous(false)
                .validationMessage("Evaluated against calculation reference date")
                .build();
    }
}


package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OccurrencePreviewDto {

    private int occurrenceIndex;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime endTime;

    private boolean isHolidayAdjusted;
    private String holidayName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate originalDate;

    private String adjustmentReason;

    public boolean getHolidayAdjusted() {
        return isHolidayAdjusted;
    }
}

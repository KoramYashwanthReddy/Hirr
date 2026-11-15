package com.hyrrapp.modules.support.businesshours.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HolidayEntryDto {

    private String id;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate holidayDate;

    private String name;
    private boolean recurringAnnual;

    public void validate() {
        if (holidayDate == null) {
            throw new IllegalArgumentException("holidayDate is required");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Holiday name is required");
        }
    }
}


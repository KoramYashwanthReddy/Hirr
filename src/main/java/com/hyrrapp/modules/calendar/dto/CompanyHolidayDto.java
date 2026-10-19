package com.hyrrapp.modules.calendar.dto;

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
public class CompanyHolidayDto {

    private Long id;
    private Long companyId;
    private String name;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate holidayDate;

    private boolean isRecurringYearly;
}

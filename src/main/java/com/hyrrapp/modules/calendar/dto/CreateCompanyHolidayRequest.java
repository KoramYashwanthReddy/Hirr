package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCompanyHolidayRequest {

    @NotBlank(message = "Holiday name is required")
    @Size(max = 100, message = "Holiday name must not exceed 100 characters")
    private String name;

    @NotNull(message = "Holiday date is required")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate holidayDate;

    @Builder.Default
    private Boolean isRecurringYearly = false;
}

package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.CalendarScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCalendarRequest {

    @NotBlank(message = "Calendar name is required")
    @Size(max = 150, message = "Calendar name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @NotNull(message = "Calendar scope is required")
    private CalendarScope scope;

    private Long companyId;

    @Size(max = 50, message = "Timezone must not exceed 50 characters")
    private String timezone;

    @Size(max = 30, message = "Color must not exceed 30 characters")
    private String color;

    private Boolean isPrimary;
}

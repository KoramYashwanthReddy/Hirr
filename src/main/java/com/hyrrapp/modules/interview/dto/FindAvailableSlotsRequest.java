package com.hyrrapp.modules.interview.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FindAvailableSlotsRequest {

    @NotNull(message = "From date is required")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fromDate;

    @NotNull(message = "To date is required")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate toDate;

    @Builder.Default
    private Integer durationMinutes = 60;

    @Builder.Default
    private String timezone = "UTC";

    @Builder.Default
    private List<Long> interviewerIds = new ArrayList<>();
}


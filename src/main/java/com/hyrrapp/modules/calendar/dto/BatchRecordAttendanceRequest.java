package com.hyrrapp.modules.calendar.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchRecordAttendanceRequest {

    @NotEmpty(message = "Attendance records cannot be empty")
    @Valid
    @Builder.Default
    private List<ParticipantAttendanceRecordDto> records = new ArrayList<>();
}

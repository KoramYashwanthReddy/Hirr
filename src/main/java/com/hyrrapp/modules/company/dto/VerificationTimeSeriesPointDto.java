package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationTimeSeriesPointDto {

    private LocalDate date;
    private long submittedCount;
    private long approvedCount;
    private long rejectedCount;
}

package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataRetentionPolicyDto {

    private int exportRetentionDays;
    private int completedJobRetentionDays;
    private int deadLetteredJobRetentionDays;
    private int syncEventRetentionDays;
    private int quarantinedDocRetentionDays;
    private boolean automatedRetentionEnabled;
    private String retentionCron;
}

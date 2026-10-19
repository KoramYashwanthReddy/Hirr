package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CalendarDisasterRecoveryPlanDto {

    private int targetRtoMinutes; // Recovery Time Objective

    private int targetRpoMinutes; // Recovery Point Objective

    private String disasterRecoveryTier;

    private String backupStrategy;

    private List<String> criticalTables;

    private List<String> recoveryProcedures;

    private List<String> verificationProcedures;

    private List<String> escalationContacts;

    private String status;
}
